import { type Browser, type BrowserContext, type Page, expect, test } from "@playwright/test";

import { AGENT_CHAT, SEARCH_TEAM, resetOnboardingFixture } from "../lib/onboarding";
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

test.beforeAll(async ({ browser }: { browser: Browser }) => {
  await resetOnboardingFixture(browser);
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

  test("高鹏 signs in, clicks 「Create project」 for agent-chat and opens its 「日志」 and 「提示词库」", async ({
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
    await expect(page.getByRole("heading", { name: "Projects" })).toBeVisible();
    await page.getByRole("button", { name: "Create project" }).first().click();
    await page.getByPlaceholder("Project name").fill(AGENT_CHAT);
    await page.getByRole("dialog").getByRole("button", { name: "Create project" }).click();

    await page.goto(`/${SEARCH_TEAM}/projects`);
    await page.getByRole("cell", { name: AGENT_CHAT, exact: true }).click();
    await expect(page).toHaveURL(new RegExp(`/${SEARCH_TEAM}/projects/[^/]+`));
    const project = page.getByRole("navigation", { name: "项目" });

    await project.getByRole("link", { name: "日志" }).click();
    await expect(page).toHaveURL(/\/logs/);
    await expect(page.getByText(AGENT_CHAT).first()).toBeVisible();

    await project.getByRole("link", { name: "提示词库" }).click();
    await expect(page).toHaveURL(/\/prompts/);
    await expect(page.getByRole("heading", { name: "Prompt library" })).toBeVisible();

    expect(failures, "Opik API calls refused while 高鹏 worked").toEqual([]);
    await page.close();
  });

  test("何芳 signs in and sees agent-chat but no 「Create project」; creating one directly is refused", async ({
    browser,
  }) => {
    const heFang = await as(browser, "he.fang");
    const page = await pageOf(heFang);
    await page.goto(`/${SEARCH_TEAM}/projects`);

    await expect(page.getByRole("heading", { name: "Projects" })).toBeVisible();
    await expect(page.getByText(AGENT_CHAT, { exact: true })).toBeVisible();
    await expect(page.getByRole("button", { name: "Create project" })).toHaveCount(0);
    await page.close();

    const name = "us-acc-01-refused-project";
    const refused = await opik(heFang.request, SEARCH_TEAM).post("/projects/", { name });
    expect([401, 403]).toContain(refused.status());
    const left = await opik((await as(browser, "gao.peng")).request, SEARCH_TEAM).get(`/projects?name=${name}`);
    expect(((await left.json()).content ?? []).length).toBe(0);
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
