import { type APIResponse, type Browser, type BrowserContext, type Page, expect, test } from "@playwright/test";

import {
  AGENT_CHAT,
  HELPFULNESS,
  ONLINE_ASSISTANT,
  SEARCH_TEAM,
  SMOKE,
  type SampleProject,
  resetOnboardingFixture,
} from "../lib/onboarding";
import { CS, RD, opik, signedInAs } from "../lib/people";
import { expectNoProjects } from "../lib/stack";

// US-ACC-01 · 场景一「新项目组入驻」 on the real stack: Opik's frontend with the enterprise plugin, Opik's backend
// calling back the real management service, real MySQL/ClickHouse. Only the identity source is the local stub.
// Every run starts from resetOnboardingFixture, so the script can be run again on the same stack (AC-4).
test.describe.configure({ mode: "serial" });

const people: Record<string, BrowserContext> = {};

/** Signs this person in through the stub identity source, once per run, like a real login. */
const as = async (browser: Browser, account: string) => {
  people[account] ??= await signedInAs(browser, account);
  return people[account];
};

const sidebar = (page: Page) => page.getByRole("navigation");

// Opik's own words show in Chinese by default (EN-06). A button or heading that must be absent is looked for in
// both languages, so the check still means something whatever language the page is in.
const CREATE_PROJECT = /^(新建项目|Create project)$/;

/**
 * A page for this person. Opik greets a workspace it has not seen yet with its own "Welcome to Opik" wizard; the person
 * skips it whenever it shows up, as they would.
 */
const pageOf = async (context: BrowserContext) => {
  const page = await context.newPage();
  await page.addLocatorHandler(page.getByRole("dialog", { name: "Welcome to Opik 🚀" }), async () => {
    await page.getByRole("button", { name: "Skip and go to Opik" }).click();
  });
  return page;
};

const expectRefused = (response: APIResponse) => expect([401, 403]).toContain(response.status());

/** How many items a page of Opik's list API holds. */
const count = async (response: APIResponse) => {
  expect(response.status(), await response.text()).toBe(200);
  return ((await response.json()).content ?? []).length as number;
};

const scoresOf = async (reader: BrowserContext, sample: SampleProject) => {
  const response = await opik(reader.request, sample.workspace).get(`/traces/${sample.traceId}`);
  expect(response.status()).toBe(200);
  return ((await response.json()).feedback_scores ?? []) as Array<{ name: string; value: number }>;
};

let fixture: Awaited<ReturnType<typeof resetOnboardingFixture>>;

test.beforeAll(async ({ browser }: { browser: Browser }) => {
  fixture = await resetOnboardingFixture(browser);
});

test.afterAll(async () => {
  for (const context of Object.values(people)) await context.close();
});

// AC-1 · 从建工作区到在原有页面里干活
test.describe("US-ACC-01 AC-1 from creating the workspace to working in Opik's own pages", () => {
  test("张伟 creates rd-search-team with 赵敏 as its first manager", async ({ browser }) => {
    const page = await pageOf(await as(browser, "zhang.wei"));
    await page.goto("/admin/workspaces");

    await page.getByRole("button", { name: "创建工作区" }).click();
    const dialog = page.getByRole("dialog");
    await dialog.getByPlaceholder("例如 rd-search-team").fill(SEARCH_TEAM);
    await dialog.getByPlaceholder("按姓名、账号或部门搜索员工").fill("赵敏");
    await dialog.getByRole("button", { name: /赵敏/ }).click();
    await dialog.getByRole("button", { name: "创建", exact: true }).click();

    await expect(dialog).toHaveCount(0);
    const row = page.getByRole("row", { name: new RegExp(SEARCH_TEAM) });
    await expect(row).toBeVisible();
    await expect(row).toContainText("赵敏");
    await page.close();
  });

  test("赵敏 signs in, lands in rd-search-team and adds 高鹏 as Write and 何芳 as Read in 「访问管理」", async ({
    browser,
  }) => {
    const page = await pageOf(await as(browser, "zhao.min"));
    await page.goto("/");
    await expect(page).toHaveURL(new RegExp(`/${SEARCH_TEAM}/`));

    await sidebar(page).getByRole("link", { name: "访问管理" }).click();
    for (const [name, role, submit] of [
      ["高鹏", "write", "添加 1 名成员"],
      ["何芳", "read", "添加 1 名成员"],
    ]) {
      await page.getByRole("button", { name: "添加成员" }).click();
      const dialog = page.getByRole("dialog");
      await dialog.getByPlaceholder("按姓名、账号或部门搜索员工").fill(name);
      await dialog.getByRole("checkbox", { name: new RegExp(name) }).check();
      await dialog.getByLabel("工作区角色").selectOption(role);
      await dialog.getByRole("button", { name: submit }).click();
      await expect(dialog).toHaveCount(0);
    }

    await expect(page.getByRole("row", { name: /高鹏/ })).toContainText("读写");
    await expect(page.getByRole("row", { name: /何芳/ })).toContainText("只读");
    await page.close();
  });

  test("高鹏 signs in, clicks 「新建项目」 for agent-chat and opens its 「日志」 and 「提示词库」", async ({
    browser,
  }) => {
    const gaoPeng = await as(browser, "gao.peng");
    const page = await pageOf(gaoPeng);
    const failures: string[] = [];
    page.on("response", (response) => {
      if (response.url().includes("/api/") && [401, 403].includes(response.status())) {
        failures.push(`${response.status()} ${response.url()}`);
      }
    });
    await page.goto("/");
    await expect(page).toHaveURL(new RegExp(`/${SEARCH_TEAM}/`));

    await sidebar(page).getByRole("link", { name: "项目" }).click();
    await expect(page.getByRole("heading", { name: "项目", exact: true })).toBeVisible();
    await page.getByRole("button", { name: "新建项目", exact: true }).first().click();
    await page.getByPlaceholder("Project name").fill(AGENT_CHAT);
    await page.getByRole("dialog").getByRole("button", { name: "新建项目", exact: true }).click();

    await page.goto(`/${SEARCH_TEAM}/projects`);
    await page.getByRole("cell", { name: AGENT_CHAT, exact: true }).click();
    await expect(page).toHaveURL(new RegExp(`/${SEARCH_TEAM}/projects/[^/]+`));
    const project = page.getByRole("navigation", { name: "项目" });

    await project.getByRole("link", { name: "日志" }).click();
    await expect(page).toHaveURL(/\/logs/);
    await expect(page.getByText(AGENT_CHAT).first()).toBeVisible();

    await project.getByRole("link", { name: "提示词库" }).click();
    await expect(page).toHaveURL(/\/prompts/);
    await expect(page.getByRole("heading", { name: "提示词库", exact: true })).toBeVisible();

    expect(failures, "Opik API calls refused while 高鹏 worked").toEqual([]);
    await page.close();
  });

  test("何芳 signs in and sees agent-chat but no 「新建项目」; creating one directly is refused", async ({
    browser,
  }) => {
    const heFang = await as(browser, "he.fang");
    const page = await pageOf(heFang);
    await page.goto(`/${SEARCH_TEAM}/projects`);

    await expect(page.getByRole("heading", { name: "项目", exact: true })).toBeVisible();
    await expect(page.getByText(AGENT_CHAT, { exact: true })).toBeVisible();
    await expect(page.getByRole("button", { name: CREATE_PROJECT })).toHaveCount(0);
    await page.close();

    const name = "us-acc-01-refused-project";
    expectRefused(await opik(heFang.request, SEARCH_TEAM).post("/projects/", { name }));
    expect(await count(await opik((await as(browser, "gao.peng")).request, SEARCH_TEAM).get(`/projects?name=${name}`))).toBe(0);
  });
});

// AC-2 · 别的项目组看不到这个工作区
test.describe("US-ACC-01 AC-2 another team cannot see rd-search-team", () => {
  test("李娜's workspace switcher does not offer rd-search-team", async ({ browser }) => {
    const page = await pageOf(await as(browser, "li.na"));
    await page.goto(`/${RD}/overview`);

    await page.getByRole("button", { name: "切换工作区" }).click();
    const menu = page.getByRole("menu");
    await expect(menu.getByRole("menuitem", { name: RD })).toBeVisible();
    await expect(menu.getByRole("menuitem", { name: CS })).toBeVisible();
    await expect(menu.getByRole("menuitem", { name: SEARCH_TEAM })).toHaveCount(0);
    await page.close();
  });

  test("李娜 asking Opik for rd-search-team's projects directly is refused and gets none", async ({ browser }) => {
    const response = await opik((await as(browser, "li.na")).request, SEARCH_TEAM).get("/projects");

    // GET /v1/private/projects is on Opik's public-read list: refused for a non-member, Opik asks the management
    // service for the workspace id as a public read, is answered 400 and refuses with 400 (opik-permission-mapping.md
    // 「公开可见」回退的返回码, measured in EN-01). Any of these is a refusal; what matters is that no project comes back.
    expect([400, 401, 403]).toContain(response.status());
    await expectNoProjects(response);
  });
});

// AC-3 · 按冒烟清单抽查每个角色（ui.md 原有页面按角色冒烟清单）
test.describe("US-ACC-01 AC-3 the role smoke list, person by person", () => {
  const projectPage = (sample: SampleProject, segment: string) =>
    `/${sample.workspace}/projects/${sample.projectId}/${segment}`;

  /** Opik refusing anything while the page works: the role may open it. */
  const refusalsOn = (page: Page) => {
    const refused: string[] = [];
    page.on("response", (response) => {
      if (response.url().includes("/api/") && [401, 403].includes(response.status())) {
        refused.push(`${response.status()} ${response.url()}`);
      }
    });
    return refused;
  };

  const createProjectThroughThePage = async (page: Page, workspace: string, name: string) => {
    await page.goto(`/${workspace}/projects`);
    await page.getByRole("button", { name: "新建项目", exact: true }).first().click();
    await page.getByPlaceholder("Project name").fill(name);
    await page.getByRole("dialog").getByRole("button", { name: "新建项目", exact: true }).click();
    await expect(page.getByRole("dialog")).toHaveCount(0);
  };

  /**
   * Opik's creating buttons: 「新建…」/「创建…」 where the glossary has them, 「Create …」 where it does not (EN-06), and
   * the prompt library's 「Prompt」 menu.
   */
  const CREATE = /^(新建|创建|Create|Prompt$)/;

  const workspaceMenu = (page: Page) => page.getByRole("navigation", { name: "工作区" });
  const projectMenu = (page: Page) => page.getByRole("navigation", { name: "项目" });

  test("管理 · 李娜 creates a project, opens the four Configuration tabs and 「访问管理」", async ({ browser }) => {
    const liNa = await as(browser, "li.na");
    const page = await pageOf(liNa);
    const refused = refusalsOn(page);

    await createProjectThroughThePage(page, RD, SMOKE.managerProject);
    await expect.poll(async () => count(await opik(liNa.request, RD).get(`/projects?name=${SMOKE.managerProject}`))).toBe(1);

    await page.goto(`/${RD}/overview`);
    await workspaceMenu(page).getByRole("link", { name: "配置" }).click();
    for (const tab of ["反馈定义", "环境", "AI 供应商", "工作区偏好"]) {
      await page.getByRole("tab", { name: tab, exact: true }).click();
      await expect(page.getByRole("tab", { name: tab, exact: true })).toHaveAttribute("aria-selected", "true");
    }

    await workspaceMenu(page).getByRole("link", { name: "访问管理" }).click();
    await expect(page.getByRole("heading", { name: "访问管理" })).toBeVisible();
    await expect(page.getByRole("row", { name: /王磊/ })).toBeVisible();

    expect(refused, "Opik refusing 李娜").toEqual([]);
    await page.close();
  });

  test("读写 · 王磊 creates a project, a prompt and a dataset and opens the prompt playground", async ({ browser }) => {
    const wangLei = await as(browser, "wang.lei");
    const page = await pageOf(wangLei);
    const refused = refusalsOn(page);
    const api = opik(wangLei.request, RD);

    await createProjectThroughThePage(page, RD, SMOKE.writerProject);
    await expect.poll(async () => count(await api.get(`/projects?name=${SMOKE.writerProject}`))).toBe(1);

    await page.goto(projectPage(fixture.rd, "prompts"));
    // An empty library offers 「Create a text prompt」; otherwise the 「Prompt」 menu holds 「Text prompt」.
    const createPrompt = page.getByRole("button", { name: /^(Create a text prompt|Prompt$)/ }).first();
    await expect(createPrompt).toBeVisible();
    if ((await createPrompt.textContent())?.trim() === "Prompt") {
      await createPrompt.click();
      await page.getByRole("menuitem", { name: /Text prompt/ }).click();
    } else {
      await createPrompt.click();
    }
    const promptSheet = page.getByRole("dialog");
    await promptSheet.getByRole("textbox", { name: "名称", exact: true }).fill(SMOKE.writerPrompt);
    await promptSheet.getByRole("textbox", { name: "Type your prompt..." }).fill("请回答：{{question}}");
    await promptSheet.getByRole("button", { name: "创建提示词", exact: true }).click();
    await expect.poll(async () => count(await api.get(`/prompts?name=${SMOKE.writerPrompt}`))).toBe(1);

    await page.goto(projectPage(fixture.rd, "datasets"));
    // An empty list offers the ways to create right on the page; otherwise they sit behind 「创建数据集」.
    const createOrSdk = page.getByRole("button", { name: /^(Use SDK|创建数据集)/ }).first();
    await expect(createOrSdk).toBeVisible();
    if ((await createOrSdk.textContent())?.startsWith("Use SDK")) {
      await createOrSdk.click();
    } else {
      await createOrSdk.click();
      await page.getByRole("menuitem", { name: /Use SDK/ }).click();
    }
    // Opik's dataset sheet is not announced as a dialog: its name field and button are found on the page.
    await page.getByPlaceholder("Name your dataset...").fill(SMOKE.writerDataset);
    await page.getByRole("button", { name: "创建数据集", exact: true }).last().click();
    await expect.poll(async () => count(await api.get(`/datasets?name=${SMOKE.writerDataset}`))).toBe(1);

    await page.goto(projectPage(fixture.rd, "overview"));
    await projectMenu(page).getByRole("link", { name: "提示词调试台" }).click();
    await expect(page).toHaveURL(/\/playground/);
    await expect(page.getByRole("heading", { name: "调试台", exact: true })).toBeVisible();

    expect(refused, "Opik refusing 王磊").toEqual([]);
    await page.close();
  });

  test("读写 · 王磊 sees neither 「配置」 nor 「访问管理」, and changing AI providers or preferences directly is refused", async ({
    browser,
  }) => {
    const wangLei = await as(browser, "wang.lei");
    const liNa = await as(browser, "li.na");
    const page = await pageOf(wangLei);
    await page.goto(`/${RD}/overview`);
    await expect(workspaceMenu(page).getByRole("link", { name: "项目" })).toBeVisible();
    await expect(workspaceMenu(page).getByRole("link", { name: "配置" })).toHaveCount(0);
    await expect(workspaceMenu(page).getByRole("link", { name: "访问管理" })).toHaveCount(0);
    await page.close();

    const providersBefore = await count(await opik(liNa.request, RD).get("/llm-provider-key"));
    expectRefused(
      await opik(wangLei.request, RD).post("/llm-provider-key", {
        provider: "openai",
        api_key: "sk-us-acc-01-not-a-real-key",
      }),
    );
    expect(await count(await opik(liNa.request, RD).get("/llm-provider-key"))).toBe(providersBefore);

    const preferences = async () => (await opik(liNa.request, RD).get("/workspaces/configurations")).text();
    const preferencesBefore = await preferences();
    expectRefused(await opik(wangLei.request, RD).put("/workspaces/configurations", { timeout_to_mark_thread_as_inactive: "PT1H" }));
    expect(await preferences()).toBe(preferencesBefore);
  });

  test("只读 · 刘洋 opens logs, dashboards, prompts, datasets, experiments and annotation queues with no 「Create」", async ({
    browser,
  }) => {
    const page = await pageOf(await as(browser, "liu.yang"));
    const refused = refusalsOn(page);

    for (const segment of ["logs", "dashboards", "prompts", "datasets", "experiments", "annotation-queues"]) {
      await page.goto(projectPage(fixture.rd, segment));
      await expect(page, `刘洋 stays on ${segment}`).toHaveURL(new RegExp(`/projects/${fixture.rd.projectId}/${segment}`));
      await expect(page.locator("main h1").first()).toBeVisible();
      // Opik draws its 「Create」 buttons once the page's data is in: look for them only after that.
      await page.waitForLoadState("networkidle");
      await expect(page.locator("main").getByRole("button", { name: CREATE }), `「Create」 on ${segment}`).toHaveCount(0);
    }

    await expect(projectMenu(page).getByRole("link", { name: "日志" })).toBeVisible();
    await expect(projectMenu(page).getByRole("link", { name: "提示词调试台" })).toHaveCount(0);
    await expect(projectMenu(page).getByRole("link", { name: "Agent 调试台" })).toHaveCount(0);

    await page.goto(projectPage(fixture.rd, `annotation-queues/${fixture.rd.queueId}`));
    await expect(page.getByRole("button", { name: "Export queue" })).toBeVisible();
    await expect(page.getByRole("button", { name: /^(开始标注|Annotate)$/ })).toHaveCount(0);

    expect(refused, "Opik refusing 刘洋").toEqual([]);
    await page.close();
  });

  test("只读 · 刘洋 creating a prompt or scoring a trace directly is refused and changes nothing", async ({ browser }) => {
    const liuYang = await as(browser, "liu.yang");
    const wangLei = await as(browser, "wang.lei");
    const name = "us-acc-01-refused-prompt";

    expectRefused(await opik(liuYang.request, RD).post("/prompts", { name, template: "hi" }));
    expect(await count(await opik(wangLei.request, RD).get(`/prompts?name=${name}`))).toBe(0);

    const before = await scoresOf(wangLei, fixture.rd);
    expectRefused(
      await opik(liuYang.request, RD).put(`/traces/${fixture.rd.traceId}/feedback-scores`, {
        name: HELPFULNESS,
        value: 1,
        source: "ui",
      }),
    );
    expect(await scoresOf(wangLei, fixture.rd)).toEqual(before);
  });

  test("标注 · 陈静 opens the logs, scores a trace and starts annotating in the queue", async ({ browser }) => {
    const chenJing = await as(browser, "chen.jing");
    const page = await pageOf(chenJing);
    const refused = refusalsOn(page);

    await page.goto(projectPage(fixture.cs, "logs"));
    await expect(page.getByRole("row", { name: /七天内可申请退货。/ }).first()).toBeVisible();
    const scored = await opik(chenJing.request, CS).put(`/traces/${fixture.cs.traceId}/feedback-scores`, {
      name: HELPFULNESS,
      value: 1,
      source: "ui",
    });
    expect(scored.status(), await scored.text()).toBe(204);
    await expect
      .poll(async () => (await scoresOf(chenJing, fixture.cs)).map(({ name, value }) => [name, value]))
      .toContainEqual([HELPFULNESS, 1]);

    await page.goto(projectPage(fixture.cs, `annotation-queues/${fixture.cs.queueId}`));
    const annotate = page.getByRole("link", { name: "开始标注", exact: true });
    await expect(annotate).toBeVisible();
    await page.goto((await annotate.getAttribute("href"))!);
    await page.getByRole("button", { name: /^(Start|Resume) annotating$/ }).click();
    await expect(page.getByRole("button", { name: /^(Start|Resume) annotating$/ })).toHaveCount(0);
    await expect(page.getByText(HELPFULNESS).first()).toBeVisible();

    expect(refused, "Opik refusing 陈静").toEqual([]);
    await page.close();
  });

  test("标注 · 陈静 has no 「新建项目」 nor prompts, datasets or dashboards, and creating a project directly is refused", async ({
    browser,
  }) => {
    const chenJing = await as(browser, "chen.jing");
    const page = await pageOf(chenJing);
    await page.goto(`/${CS}/projects`);
    await expect(page.getByRole("heading", { name: "项目", exact: true })).toBeVisible();
    await expect(page.getByText(ONLINE_ASSISTANT, { exact: true })).toBeVisible();
    await expect(page.getByRole("button", { name: CREATE_PROJECT })).toHaveCount(0);
    await expect(workspaceMenu(page).getByRole("link", { name: "仪表盘" })).toHaveCount(0);

    await page.goto(projectPage(fixture.cs, "logs"));
    await expect(projectMenu(page).getByRole("link", { name: "日志" })).toBeVisible();
    for (const hidden of ["提示词库", "数据集", "仪表盘"]) {
      await expect(projectMenu(page).getByRole("link", { name: hidden })).toHaveCount(0);
    }
    await page.close();

    const name = "us-acc-01-refused-project";
    expectRefused(await opik(chenJing.request, CS).post("/projects/", { name }));
    expect(await count(await opik((await as(browser, "zhou.ting")).request, CS).get(`/projects?name=${name}`))).toBe(0);
  });
});
