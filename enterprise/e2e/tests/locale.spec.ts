import { expect, test } from "@playwright/test";

// EN-04 · every test gets a fresh BrowserContext, i.e. a browser that never opened the product.
test.describe("EN-04 the login page language", () => {
  test("AC-1 a fresh browser shows the login page in Chinese", async ({ page }) => {
    await page.goto("/login");

    await expect(page.getByRole("button", { name: "使用企业账号登录" })).toBeVisible();
    await expect(page.getByRole("button", { name: "English" })).toBeVisible();
  });

  test("AC-2 English from the top-right link, AC-3 still English after a reload", async ({ page }) => {
    await page.goto("/login");

    await page.getByRole("button", { name: "English" }).click();

    await expect(page.getByRole("button", { name: "Sign in with company account" })).toBeVisible();
    await expect(page.getByRole("button", { name: "中文" })).toBeVisible();

    await page.reload();

    await expect(page.getByRole("button", { name: "Sign in with company account" })).toBeVisible();
    await expect(page.getByRole("button", { name: "中文" })).toBeVisible();
  });
});
