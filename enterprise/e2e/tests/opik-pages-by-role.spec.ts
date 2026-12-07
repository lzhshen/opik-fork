import { type APIResponse, type Browser, type BrowserContext, expect, test } from "@playwright/test";

import { CS, RD, opik, seedWorkspaces, signedInAs } from "../lib/people";

// US-NAV-02 on the real stack: Opik's frontend with the enterprise plugin, Opik's backend calling back the real
// management service, real MySQL/ClickHouse. Only the identity source is the local stub.
test.describe.configure({ mode: "serial" });

const SUPPORT_AGENT = "support-agent";
const ONLINE_ASSISTANT = "online-assistant";
const TMP_CHECK = "tmp-check";

// Opik's own words show in Chinese by default (EN-06). A button or heading that must be absent is looked for in
// both languages, so the check still means something whatever language the page is in.
const CREATE_PROJECT = /^(新建项目|Create project)$/;

const people: Record<string, BrowserContext> = {};
const as = (account: string) => people[account];

const ensureProject = async (account: string, workspace: string, name: string) => {
  const response = await opik(as(account).request, workspace).post("/projects/", { name });
  expect([201, 409], `creating ${name}: ${await response.text()}`).toContain(response.status());
};

const logTrace = async (account: string, workspace: string, project: string): Promise<string> => {
  const response = await opik(as(account).request, workspace).post("/traces", {
    project_name: project,
    name: "us-nav-02",
    start_time: new Date().toISOString(),
    input: { question: "退货流程是什么？" },
  });
  expect(response.status(), await response.text()).toBe(201);
  const id = response.headers().location?.split("/").pop();
  expect(id).toBeTruthy();
  // ClickHouse makes the trace readable a moment after it is accepted.
  await expect
    .poll(async () => (await opik(as(account).request, workspace).get(`/traces/${id}`)).status())
    .toBe(200);
  return id!;
};

const feedbackScores = async (account: string, workspace: string, traceId: string) => {
  const response = await opik(as(account).request, workspace).get(`/traces/${traceId}`);
  expect(response.status()).toBe(200);
  return ((await response.json()).feedback_scores ?? []) as Array<{ name: string; value: number }>;
};

const total = async (response: APIResponse) => {
  expect(response.status(), await response.text()).toBe(200);
  const body = await response.json();
  return (body.content ?? []).length as number;
};

const expectRefused = (response: APIResponse) => expect([401, 403]).toContain(response.status());

let rdTrace: string;
let csTrace: string;

test.beforeAll(async ({ browser }: { browser: Browser }) => {
  await seedWorkspaces(browser);
  for (const account of ["li.na", "wang.lei", "liu.yang", "chen.jing", "zhou.ting"]) {
    people[account] = await signedInAs(browser, account);
  }
  await ensureProject("li.na", RD, SUPPORT_AGENT);
  await ensureProject("zhou.ting", CS, ONLINE_ASSISTANT);
  rdTrace = await logTrace("wang.lei", RD, SUPPORT_AGENT);
  csTrace = await logTrace("li.na", CS, ONLINE_ASSISTANT);
});

test.afterAll(async () => {
  for (const context of Object.values(people)) await context.close();
});

// AC-2 · 绕过页面直接请求接口同样被拒
test.describe("US-NAV-02 AC-2 a write sent straight to Opik's API is refused and changes nothing", () => {
  test("刘洋 creating a prompt in rd-agent-platform", async () => {
    const name = "us-nav-02-refused-prompt";
    const before = await total(await opik(as("wang.lei").request, RD).get(`/prompts?name=${name}`));

    expectRefused(await opik(as("liu.yang").request, RD).post("/prompts", { name, template: "hi" }));

    expect(await total(await opik(as("wang.lei").request, RD).get(`/prompts?name=${name}`))).toBe(before);
  });

  test("刘洋 deleting a trace in rd-agent-platform", async () => {
    expectRefused(await opik(as("liu.yang").request, RD).post("/traces/delete", { ids: [rdTrace] }));

    expect((await opik(as("wang.lei").request, RD).get(`/traces/${rdTrace}`)).status()).toBe(200);
  });

  test("刘洋 scoring a trace in rd-agent-platform", async () => {
    const before = await feedbackScores("wang.lei", RD, rdTrace);

    expectRefused(
      await opik(as("liu.yang").request, RD).put(`/traces/${rdTrace}/feedback-scores`, {
        name: "helpfulness",
        value: 1,
        source: "ui",
      }),
    );

    expect(await feedbackScores("wang.lei", RD, rdTrace)).toEqual(before);
  });

  test("陈静 creating a project in cs-chatbot", async () => {
    const name = "us-nav-02-refused-project";

    expectRefused(await opik(as("chen.jing").request, CS).post("/projects/", { name }));

    expect(await total(await opik(as("li.na").request, CS).get(`/projects?name=${name}`))).toBe(0);
  });

  test("王磊 changing rd-agent-platform's AI provider configuration", async () => {
    const before = await total(await opik(as("li.na").request, RD).get("/llm-provider-key"));

    expectRefused(
      await opik(as("wang.lei").request, RD).post("/llm-provider-key", {
        provider: "openai",
        api_key: "sk-us-nav-02-not-a-real-key",
      }),
    );

    expect(await total(await opik(as("li.na").request, RD).get("/llm-provider-key"))).toBe(before);
  });
});

// AC-1 (smoke) & AC-3 · 有权限的操作照常完成
test.describe("US-NAV-02 AC-1 & AC-3 the Projects page follows the role", () => {
  test.beforeAll(async () => {
    const list = await opik(as("wang.lei").request, RD).get(`/projects?name=${TMP_CHECK}`);
    for (const project of (await list.json()).content ?? []) {
      if (project.name === TMP_CHECK) await opik(as("wang.lei").request, RD).delete(`/projects/${project.id}`);
    }
  });

  test("刘洋 sees no 「Create project」 in rd-agent-platform", async () => {
    const page = await as("liu.yang").newPage();
    await page.goto(`/${RD}/projects`);

    await expect(page.getByRole("heading", { name: "项目", exact: true })).toBeVisible();
    await expect(page.getByText(SUPPORT_AGENT)).toBeVisible();
    await expect(page.getByRole("button", { name: CREATE_PROJECT })).toHaveCount(0);
    await page.close();
  });

  test("王磊 clicks 「Create project」 in rd-agent-platform, creates tmp-check and finds it in the list", async () => {
    const page = await as("wang.lei").newPage();
    await page.goto(`/${RD}/projects`);

    await page.getByRole("button", { name: "新建项目", exact: true }).first().click();
    await page.getByPlaceholder("Project name").fill(TMP_CHECK);
    await page.getByRole("dialog").getByRole("button", { name: "新建项目", exact: true }).click();
    await page.goto(`/${RD}/projects`);

    await expect(page.getByText(TMP_CHECK, { exact: true })).toBeVisible();
    expect(await total(await opik(as("liu.yang").request, RD).get(`/projects?name=${TMP_CHECK}`))).toBe(1);
    await page.close();
  });
});

// AC-4 · 标注角色能标注但不能创建
test.describe("US-NAV-02 AC-4 Annotate scores a trace but cannot create", () => {
  test("陈静 adds a feedback score to an online-assistant trace and it is saved", async () => {
    const response = await opik(as("chen.jing").request, CS).put(`/traces/${csTrace}/feedback-scores`, {
      name: "helpfulness",
      value: 1,
      source: "ui",
    });
    expect(response.status(), await response.text()).toBe(204);

    await expect
      .poll(async () => (await feedbackScores("chen.jing", CS, csTrace)).map(({ name, value }) => [name, value]))
      .toContainEqual(["helpfulness", 1]);
  });

  test("陈静 creating a dataset in cs-chatbot directly is refused and none appears", async () => {
    const name = "us-nav-02-refused-dataset";

    expectRefused(await opik(as("chen.jing").request, CS).post("/datasets", { name }));

    expect(await total(await opik(as("li.na").request, CS).get(`/datasets?name=${name}`))).toBe(0);
  });
});

// AC-5 · 「配置」页只有管理者进得去
test.describe("US-NAV-02 AC-5 only a manager gets into the Configuration page", () => {
  test("王磊 typing rd-agent-platform's configuration address sees none of it", async () => {
    const page = await as("wang.lei").newPage();
    await page.goto(`/${RD}/configuration`);

    await expect(page).toHaveURL(new RegExp(`/${RD}/overview$`));
    await expect(page.getByRole("heading", { name: /^(配置|Configuration)$/ })).toHaveCount(0);
    await expect(page.getByRole("tab", { name: /^(AI 供应商|AI Providers)$/ })).toHaveCount(0);
    await page.close();
  });

  test("李娜 opening the same address sees its four tabs in Chinese", async () => {
    const page = await as("li.na").newPage();
    await page.goto(`/${RD}/configuration`);

    for (const tab of ["反馈定义", "环境", "AI 供应商", "工作区偏好"]) {
      await expect(page.getByRole("tab", { name: tab, exact: true })).toBeVisible();
    }
    await page.close();
  });
});
