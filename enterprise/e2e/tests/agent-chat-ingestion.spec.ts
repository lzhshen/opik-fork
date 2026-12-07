import { randomUUID } from "node:crypto";

import { type BrowserContext, type Page, expect, test } from "@playwright/test";

import { type RunningApp, ensureBuilt, startApp } from "../lib/agent-chat";
import { RD, opik, seedWorkspaces, signedInAs } from "../lib/people";
import { keyOfServiceAccount } from "../lib/service-accounts";

// US-ING-01 on the real enterprise stack: the agent-chat example (built and started as its README says, on a free
// port) reports over OTLP to Opik's backend, which calls back the real management service. Only the identity source
// is the local stub. Keys are never printed: assertion messages name the service account, not its key.
test.describe.configure({ mode: "serial" });

const PROJECT = "agent-chat";
const AGENT_CHAT_DEV = "agent-chat-dev";
const SUPPORT_AGENT_PROD = "support-agent-prod";
const FIRST = "退货政策是什么？";
const SECOND = "发票怎么开";

type OpikTrace = { id: string; input?: unknown; output?: unknown; thread_id?: string };

const people = {} as Record<"zhang.wei" | "li.na" | "wang.lei", BrowserContext>;
const keys: Record<string, string> = {};

const otlpEndpoint = () => `${process.env.OPIK_BASE_URL}/api/v1/private/otel/v1/traces`;

const appReportingWith = (serviceAccount: string) =>
  startApp({
    OPIK_OTLP_ENDPOINT: otlpEndpoint(),
    OPIK_API_KEY: keys[serviceAccount],
    OPIK_WORKSPACE: RD,
    OPIK_PROJECT_NAME: PROJECT,
  });

/** Sends one message on the app's chat page and returns the answer the page shows for it. */
const chat = async (page: Page, message: string): Promise<string> => {
  const answers = page.locator("#messages article.message.assistant[data-status='completed'] .text");
  const before = await answers.count();
  await page.locator("#prompt").fill(message);
  await page.locator("#send").click();
  await expect(answers).toHaveCount(before + 1, { timeout: 30_000 });
  return (await answers.last().textContent()) ?? "";
};

/** wang.lei's view of rd-agent-platform's traces in agent-chat (none while the project does not exist). */
const tracesInAgentChat = async (): Promise<OpikTrace[]> => {
  const response = await opik(people["wang.lei"].request, RD).get(`/traces?project_name=${PROJECT}&size=100`);
  if (response.status() === 404) return [];
  expect(response.status(), await response.text()).toBe(200);
  return (await response.json()).content ?? [];
};

const textOf = (value: unknown) => JSON.stringify(value ?? "");

test.beforeAll(async ({ browser }) => {
  test.setTimeout(600_000);
  ensureBuilt();
  await seedWorkspaces(browser);
  for (const account of ["zhang.wei", "li.na", "wang.lei"] as const) people[account] = await signedInAs(browser, account);
  keys[AGENT_CHAT_DEV] = await keyOfServiceAccount(people, AGENT_CHAT_DEV, "Write", "agent-chat 范例应用上报链路数据");
  keys[SUPPORT_AGENT_PROD] = await keyOfServiceAccount(
    people,
    SUPPORT_AGENT_PROD,
    "Read",
    "客服 Agent 线上服务运行时读取提示词",
  );
});

test.afterAll(async () => {
  for (const context of Object.values(people)) await context?.close();
});

// AC-1 · 配好 Key 后，对话出现在项目日志里 & AC-2 · 输入、输出和会话显示正确
test.describe("US-ING-01 AC-1 & AC-2 with agent-chat-dev's key, two turns show up in agent-chat as one thread", () => {
  let app: RunningApp;
  const session = `ing01-${randomUUID().slice(0, 8)}`;
  const replies: string[] = [];

  test.beforeAll(async () => {
    app = await appReportingWith(AGENT_CHAT_DEV);
  });

  test.afterAll(() => app?.stop());

  test("two turns on the chat page are answered", async ({ page }) => {
    await page.goto(`${app.url}/?session=${session}`);

    replies.push(await chat(page, FIRST));
    replies.push(await chat(page, SECOND));

    expect(replies[0]).toContain("退货");
    expect(replies[1]).toContain("发票");
  });

  test("wang.lei finds both traces in agent-chat, the first showing the question and the page's answer", async () => {
    let traces: OpikTrace[] = [];
    await expect
      .poll(async () => (traces = (await tracesInAgentChat()).filter((t) => t.thread_id === session)).length, {
        timeout: 30_000,
      })
      .toBe(2);

    const first = traces.find((t) => textOf(t.input).includes(FIRST));
    expect(first, `a trace whose input is ${FIRST}: ${JSON.stringify(traces)}`).toBeDefined();
    expect(textOf(first?.output)).toContain(JSON.stringify(replies[0]).slice(1, -1));
    expect(traces.some((t) => textOf(t.input).includes(SECOND))).toBe(true);

    const spans = await opik(people["wang.lei"].request, RD).get(
      `/spans?project_name=${PROJECT}&trace_id=${first?.id}&size=100`,
    );
    expect(spans.status(), await spans.text()).toBe(200);
    const types = ((await spans.json()).content ?? []).map((span: { type: string }) => span.type);
    expect(types, "the trace has a model call span").toContain("llm");
  });

  test("wang.lei's Threads view groups the two turns under one thread", async () => {
    const response = await opik(people["wang.lei"].request, RD).get(`/traces/threads?project_name=${PROJECT}&size=100`);
    expect(response.status(), await response.text()).toBe(200);
    const thread = ((await response.json()).content ?? []).find((row: { id: string }) => row.id === session);
    expect(thread, `thread ${session}`).toBeDefined();
    // Opik counts a question and an answer per trace (count(traces) * 2): two turns are four messages.
    expect(thread.number_of_messages).toBe(4);
  });

  test("wang.lei sees the question on agent-chat's Logs page and the conversation on its Threads view", async () => {
    const projects = await opik(people["wang.lei"].request, RD).get(`/projects?name=${PROJECT}`);
    const project = ((await projects.json()).content ?? []).find((row: { name: string }) => row.name === PROJECT);
    expect(project, "project agent-chat").toBeDefined();
    const page = await people["wang.lei"].newPage();

    await page.goto(`/${RD}/projects/${project.id}/logs?logsType=traces`);
    await expect(page.getByText(FIRST).first()).toBeVisible({ timeout: 30_000 });

    await page.goto(`/${RD}/projects/${project.id}/logs?logsType=threads`);
    // The thread id is not a default column; the row shows the thread's first question and its last answer.
    await expect(page.getByText(replies[1], { exact: true }).first()).toBeVisible({ timeout: 30_000 });
    await expect(page.getByText(FIRST, { exact: true }).first()).toBeVisible();
    await page.close();
  });
});

// AC-3 · 换成只读的 Key 时上报被拒
test.describe("US-ING-01 AC-3 with support-agent-prod's read-only key the chat still answers and nothing is added", () => {
  let app: RunningApp;

  test.beforeAll(async () => {
    app = await appReportingWith(SUPPORT_AGENT_PROD);
  });

  test.afterAll(() => app?.stop());

  test("the turn is answered, the app logs the refusal without the key, and agent-chat gets no trace", async ({
    page,
  }) => {
    const session = `ing01-ro-${randomUUID().slice(0, 8)}`;
    const before = (await tracesInAgentChat()).length;
    await page.goto(`${app.url}/?session=${session}`);

    const reply = await chat(page, FIRST);

    expect(reply).toContain("退货");
    await expect.poll(() => app.log().includes("Opik 上报被拒：HTTP 403"), { timeout: 30_000 }).toBe(true);
    expect(app.log().includes(keys[SUPPORT_AGENT_PROD]), `${SUPPORT_AGENT_PROD}'s key in the app log`).toBe(false);
    // Give ClickHouse the moment it would need to show a trace that had been accepted.
    await new Promise((resolve) => setTimeout(resolve, 2_000));
    const after = await tracesInAgentChat();
    expect(after.length).toBe(before);
    expect(after.some((t) => t.thread_id === session)).toBe(false);
  });
});
