import { randomUUID } from "node:crypto";

import { type Browser, type BrowserContext, type Page, expect, test } from "@playwright/test";

import { type RunningApp, chat, ensureBuilt, otlpEndpoint, startApp } from "../lib/agent-chat";
import { AGENT_CHAT_DEV, SUPPORT_AGENT_PROD, resetAppIngestionFixture } from "../lib/app-ingestion";
import { CS, RD, opik, signedInAs } from "../lib/people";

// US-ACC-02 · 场景二「应用接入数据」 on the real stack: 李娜 applies for agent-chat-dev in the enterprise plugin, 张伟
// approves it, 李娜 issues its key and the agent-chat example reports over OTLP to Opik's backend, which calls back the
// real management service. Only the identity source is the local stub. Keys are secrets: they are read off the page
// and handed to the app, never printed; assertion messages name the service account, not its key.
// Every run starts from resetAppIngestionFixture, so the script can be run again on the same stack (AC-5).
test.describe.configure({ mode: "serial" });

const PROJECT = "agent-chat";
const PURPOSE = "范例应用调试时上报链路数据";
const QUESTION = "退货政策是什么？";

type OpikTrace = { id: string; thread_id?: string };

const people = {} as Record<"zhang.wei" | "li.na" | "wang.lei" | "zhou.ting", BrowserContext>;
let fixture: Awaited<ReturnType<typeof resetAppIngestionFixture>>;
/** agent-chat-dev's key, as 李娜 copied it off the page. */
let devKey = "";
/** The app reporting with agent-chat-dev's key into rd-agent-platform, kept running until its key is deleted (AC-4). */
let devApp: RunningApp | undefined;

/** A page for this person; Opik's own "Welcome to Opik" wizard is skipped whenever it shows up. */
const pageOf = async (context: BrowserContext) => {
  const page = await context.newPage();
  await page.addLocatorHandler(page.getByRole("dialog", { name: "Welcome to Opik 🚀" }), async () => {
    await page.getByRole("button", { name: "Skip and go to Opik" }).click();
  });
  return page;
};

/** 李娜's 「访问管理 → 服务账号」 tab of rd-agent-platform. */
const serviceAccountsTab = async (page: Page) => {
  await page.goto(`/${RD}/access`);
  await page.getByRole("tab", { name: /服务账号/ }).click();
};

const rowOf = (page: Page, serviceAccount: string) => page.getByRole("row").filter({ hasText: serviceAccount });

/** agent-chat's traces in a workspace as `reader` sees them: how many in all, and the latest page of them. */
const tracesIn = async (reader: BrowserContext, workspace: string) => {
  const response = await opik(reader.request, workspace).get(`/traces?project_name=${PROJECT}&size=100`);
  if (response.status() === 404) return { total: 0, traces: [] as OpikTrace[] };
  expect(response.status(), await response.text()).toBe(200);
  const page = await response.json();
  return { total: page.total as number, traces: (page.content ?? []) as OpikTrace[] };
};

/** What cs-chatbot holds as its manager 周婷 sees it: its projects, and agent-chat's traces if that project is there. */
const csChatbotContents = async () => {
  const projects = await opik(people["zhou.ting"].request, CS).get("/projects?size=100");
  expect(projects.status(), await projects.text()).toBe(200);
  const names = ((await projects.json()).content ?? []).map((project: { name: string }) => project.name).sort();
  return { projects: names as string[], agentChatTraces: (await tracesIn(people["zhou.ting"], CS)).total };
};

const reportingWith = (key: string, workspace: string) =>
  startApp({ OPIK_OTLP_ENDPOINT: otlpEndpoint(), OPIK_API_KEY: key, OPIK_WORKSPACE: workspace, OPIK_PROJECT_NAME: PROJECT });

/** One turn on the app's chat page under a session of its own; the app answers whether or not Opik takes it. */
const oneTurn = async (browser: Browser, app: RunningApp): Promise<string> => {
  const session = `acc02-${randomUUID().slice(0, 8)}`;
  const page = await browser.newPage();
  await page.goto(`${app.url}/?session=${session}`);
  expect(await chat(page, QUESTION)).toContain("退货");
  await page.close();
  return session;
};

test.beforeAll(async ({ browser }) => {
  test.setTimeout(600_000);
  ensureBuilt();
  fixture = await resetAppIngestionFixture(browser);
  for (const account of ["zhang.wei", "li.na", "wang.lei", "zhou.ting"] as const) people[account] = await signedInAs(browser, account);
});

test.afterAll(async () => {
  devApp?.stop();
  for (const context of Object.values(people)) await context?.close();
});

// AC-1 · 从申请到在日志里看到数据
test.describe("US-ACC-02 AC-1 from the application to the trace in the Logs", () => {
  test("李娜 applies for agent-chat-dev as Write in 「访问管理 → 服务账号」 and it waits for approval", async () => {
    const page = await pageOf(people["li.na"]);
    await serviceAccountsTab(page);

    await page.getByRole("button", { name: "申请服务账号" }).click();
    const dialog = page.getByRole("dialog");
    await dialog.locator("#service-account-name").fill(AGENT_CHAT_DEV);
    await dialog.locator("#service-account-role").selectOption("Write");
    await dialog.locator("#service-account-purpose").fill(PURPOSE);
    await dialog.getByRole("button", { name: "提交申请" }).click();

    await expect(dialog).toHaveCount(0);
    await expect(rowOf(page, AGENT_CHAT_DEV)).toContainText("待审批");
    await expect(rowOf(page, AGENT_CHAT_DEV)).toContainText(PURPOSE);
    await page.close();
  });

  test("张伟 approves it in the admin console and it is in effect", async () => {
    const page = await pageOf(people["zhang.wei"]);
    await page.goto("/admin/service-accounts");

    const row = rowOf(page, AGENT_CHAT_DEV).filter({ hasText: RD });
    await row.getByRole("button", { name: "审批" }).click();
    await page.getByRole("dialog").getByRole("button", { name: "通过" }).click();

    await expect(page.getByRole("dialog")).toHaveCount(0);
    await expect(row).toContainText("已生效");
    await page.close();
  });

  test("李娜 adds a key, shown once in full, and closes the dialog", async () => {
    const page = await pageOf(people["li.na"]);
    await serviceAccountsTab(page);

    await rowOf(page, AGENT_CHAT_DEV).getByRole("button", { name: "管理 Key" }).click();
    const dialog = page.getByRole("dialog");
    await dialog.getByRole("button", { name: "新增 Key" }).click();
    await expect(dialog.getByText("请立即复制这把 Key。关闭后将无法再次查看。")).toBeVisible();
    devKey = ((await dialog.locator("code").textContent()) ?? "").trim();
    expect(devKey.length, `${AGENT_CHAT_DEV}'s key shown in the dialog`).toBeGreaterThan(0);
    await dialog.getByRole("button", { name: "完成" }).click();

    await expect(dialog).toHaveCount(0);
    await page.close();
  });

  test("agent-chat configured with the key answers a turn, and 王磊 sees its trace in agent-chat's 「日志」", async ({
    browser,
  }) => {
    devApp = await reportingWith(devKey, RD);
    const session = await oneTurn(browser, devApp);

    let trace: OpikTrace | undefined;
    await expect
      .poll(async () => (trace = (await tracesIn(people["wang.lei"], RD)).traces.find((t) => t.thread_id === session)), {
        timeout: 30_000,
      })
      .toBeDefined();
    expect(devApp.log().includes(devKey), `${AGENT_CHAT_DEV}'s key in the app log`).toBe(false);

    const projects = await opik(people["wang.lei"].request, RD).get(`/projects?name=${PROJECT}`);
    const project = ((await projects.json()).content ?? []).find((row: { name: string }) => row.name === PROJECT);
    const page = await pageOf(people["wang.lei"]);
    // The page's trace list is what Opik's 「日志」 table shows: this run's trace must be in it.
    const listed = page.waitForResponse(
      async (response) =>
        /\/api\/v1\/private\/traces\/?$/.test(new URL(response.url()).pathname) &&
        (await response.text()).includes(trace!.id),
      { timeout: 30_000 },
    );
    await page.goto(`/${RD}/projects/${project.id}/logs?logsType=traces`);

    await listed;
    await expect(page.getByText(QUESTION).first()).toBeVisible({ timeout: 30_000 });
    await page.close();
  });
});

/** The app logs Opik refusing its report with this status; then ClickHouse is given the moment it would need to show a
 * trace that had been accepted. */
const expectRefusedByOpik = async (app: RunningApp, status: 401 | 403) => {
  await expect.poll(() => app.log().includes(`Opik 上报被拒：HTTP ${status}`), { timeout: 30_000 }).toBe(true);
  await new Promise((resolve) => setTimeout(resolve, 2_000));
};

// AC-2 · 只读的服务账号写不进去
test.describe("US-ACC-02 AC-2 a read-only service account cannot write", () => {
  let app: RunningApp;

  test.afterAll(() => app?.stop());

  test("with support-agent-prod's key the report is refused and agent-chat's trace count does not grow", async ({
    browser,
  }) => {
    const before = await tracesIn(people["wang.lei"], RD);
    app = await reportingWith(fixture.supportAgentProdKey, RD);

    const session = await oneTurn(browser, app);

    await expectRefusedByOpik(app, 403);
    expect(app.log().includes(fixture.supportAgentProdKey), `${SUPPORT_AGENT_PROD}'s key in the app log`).toBe(false);
    const after = await tracesIn(people["wang.lei"], RD);
    expect(after.total).toBe(before.total);
    expect(after.traces.some((t) => t.thread_id === session)).toBe(false);
  });
});

// AC-3 · Key 不能用到别的工作区
test.describe("US-ACC-02 AC-3 a key cannot be used in another workspace", () => {
  let app: RunningApp;

  test.afterAll(() => app?.stop());

  test("agent-chat set to cs-chatbot with agent-chat-dev's key is refused with 403 and cs-chatbot gets no trace", async ({
    browser,
  }) => {
    const before = await csChatbotContents();
    app = await reportingWith(devKey, CS);

    await oneTurn(browser, app);

    await expectRefusedByOpik(app, 403);
    expect(app.log().includes(devKey), `${AGENT_CHAT_DEV}'s key in the app log`).toBe(false);
    expect(await csChatbotContents()).toEqual(before);
  });
});

// AC-4 · 删除 Key 后立即断开
test.describe("US-ACC-02 AC-4 a deleted key is cut off at once", () => {
  test("李娜 deletes agent-chat-dev's key; the app's next turn is refused with 401 and no trace is added", async ({
    browser,
  }) => {
    // Given: devApp has been reporting with this key into agent-chat (AC-1).
    expect(devApp, "agent-chat reporting with agent-chat-dev's key").toBeDefined();
    const page = await pageOf(people["li.na"]);
    await serviceAccountsTab(page);
    await rowOf(page, AGENT_CHAT_DEV).getByRole("button", { name: "管理 Key" }).click();
    const dialog = page.getByRole("dialog");
    // The fixture leaves agent-chat-dev with the one key 李娜 added in AC-1.
    await dialog.getByRole("button", { name: "删除" }).click();
    await expect(page.getByText("Key 已删除").first()).toBeVisible();
    await expect(dialog.getByText("没有 Key")).toBeVisible();
    await page.close();
    const before = await tracesIn(people["wang.lei"], RD);

    const session = await oneTurn(browser, devApp!);

    await expectRefusedByOpik(devApp!, 401);
    expect(devApp!.log().includes(devKey), `${AGENT_CHAT_DEV}'s key in the app log`).toBe(false);
    const after = await tracesIn(people["wang.lei"], RD);
    expect(after.total).toBe(before.total);
    expect(after.traces.some((t) => t.thread_id === session)).toBe(false);
  });
});
