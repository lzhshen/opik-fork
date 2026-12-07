import { expect, test } from "@playwright/test";

import { PROJECTS_API, expectNoProjects, serviceHealth } from "../lib/stack";

// AC-1 · 一条命令起全套
test.describe("AC-1 one command brings up the whole stack", () => {
  test("Opik frontend, Opik backend and the management service all report healthy", async ({ request }) => {
    const health = serviceHealth();
    expect(health.frontend).toBe("healthy");
    expect(health.backend).toBe("healthy");
    expect(health["management-service"]).toBe("healthy");

    expect((await request.get("/health")).status()).toBe(200);
    const management = await request.get("/enterprise-api/health");
    expect(management.status()).toBe(200);
    expect(await management.json()).toMatchObject({ status: "UP" });
  });

  for (const path of ["/", "/login"]) {
    test(`opening ${path} shows the login page rendered by the enterprise plugin`, async ({ page }) => {
      await page.goto(path);

      await expect(page.getByRole("heading", { name: "登录企业 Opik 平台" })).toBeVisible();
      await expect(page.getByRole("button", { name: "使用企业账号登录" })).toBeVisible();
    });
  }
});

// US-AUTH-01 AC-1 · 没有登录时任何页面都回到登录页
test.describe("US-AUTH-01 AC-1 without a session every page goes back to the login page", () => {
  test("opening rd-agent-platform's projects shows the login page and keeps the address to return to", async ({
    page,
  }) => {
    const opikRequests: string[] = [];
    page.on("request", (request) => {
      if (new URL(request.url()).pathname.startsWith("/api/")) opikRequests.push(request.url());
    });

    await page.goto("/rd-agent-platform/projects");

    await expect(page.getByRole("heading", { name: "登录企业 Opik 平台" })).toBeVisible();
    await expect(page.getByRole("button", { name: "使用企业账号登录" })).toBeVisible();
    await expect(page.getByRole("heading", { name: "Projects" })).toHaveCount(0);
    await expect(page.locator('form input[name="returnTo"]')).toHaveValue("/rd-agent-platform/projects");
    expect(opikRequests).toEqual([]);
  });
});

// AC-2 · 不带凭据的接口请求被拒
test.describe("AC-2 a request without credentials is refused", () => {
  // GET /v1/private/projects is one of Opik's PUBLIC_ENDPOINTS. For a named, non-default workspace Opik retries
  // as a public read and asks the management service for the workspace id; the management service answers 400,
  // so Opik refuses with 400 instead of serving the workspace publicly (opik-permission-mapping.md §8, measured
  // in EN-01).
  const cases: Array<[string, Record<string, string>, number[]]> = [
    ["no workspace header", {}, [401, 403]],
    ["the default workspace", { "Comet-Workspace": "default" }, [401, 403]],
    ["a named workspace", { "Comet-Workspace": "any-ws" }, [400]],
  ];

  for (const [scenario, headers, refusedWith] of cases) {
    test(`listing projects with ${scenario} is refused with ${refusedWith.join("/")} and no project`, async ({
      request,
    }) => {
      const response = await request.get(PROJECTS_API, { headers });

      expect(refusedWith).toContain(response.status());
      await expectNoProjects(response);
    });
  }
});
