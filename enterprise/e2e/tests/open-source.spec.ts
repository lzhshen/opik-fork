import { expect, test } from "@playwright/test";

import { PROJECTS_API, serviceHealth } from "../lib/stack";

// AC-5 · 不启用自建部分时 Opik 与开源版一致
test.describe("AC-5 without the plugin and the auth switch Opik behaves like open source", () => {
  test("no management service runs and the stack is healthy", () => {
    const health = serviceHealth();
    expect(health["management-service"]).toBeUndefined();
    expect(health.frontend).toBe("healthy");
    expect(health.backend).toBe("healthy");
  });

  test("the projects API answers without any credentials", async ({ request }) => {
    const response = await request.get(PROJECTS_API);

    expect(response.status()).toBe(200);
    expect(Array.isArray((await response.json()).content)).toBe(true);
  });

  test("the UI opens the default workspace and lists its projects without a login page", async ({ page }) => {
    await page.goto("/");

    await expect(page).toHaveURL(/\/default\/projects/);
    await expect(page.getByText("Default Project").first()).toBeVisible();
    await expect(page.getByRole("heading", { name: "登录企业 Opik 平台" })).toHaveCount(0);
  });
});
