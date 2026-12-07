import { type APIRequestContext, type BrowserContext, expect, request, test } from "@playwright/test";

import { RD, opik, seedWorkspaces, signedInAs } from "../lib/people";
import { keyOfServiceAccount, opikWithKey } from "../lib/service-accounts";

// US-SA-05 on the real stack: li.na deletes ci-regression-eval from access management; Opik calls back the real
// management service on every request (AUTH_API_KEY_RESOLUTION_CACHE_TTL_IN_SEC=0), so its keys are refused on the
// very next call, while what it wrote into Opik stays under its name. Only the identity source is the local stub.
// Keys are never printed: assertion messages only name the service account.
test.describe.configure({ mode: "serial" });

const CI_REGRESSION_EVAL = "ci-regression-eval";
const PURPOSE = "CI 流水线跑回归评测，写入实验结果";

let people: { "zhang.wei": BrowserContext; "li.na": BrowserContext };
let application: APIRequestContext;
const keys: string[] = [];
let regressionCheckId: string;

test.beforeAll(async ({ browser }) => {
  await seedWorkspaces(browser);
  people = { "zhang.wei": await signedInAs(browser, "zhang.wei"), "li.na": await signedInAs(browser, "li.na") };
  application = await request.newContext({ baseURL: process.env.OPIK_BASE_URL });
  // In effect with two keys (a re-run, or the keys spec before, left it: two fresh keys of the same account).
  keys.push(await keyOfServiceAccount(people, CI_REGRESSION_EVAL, "Write", PURPOSE));
  keys.push(await keyOfServiceAccount(people, CI_REGRESSION_EVAL, "Write", PURPOSE));
});

test.afterAll(async () => {
  await application?.dispose();
  for (const context of Object.values(people ?? {})) await context.close();
});

test.describe("US-SA-05 deleting ci-regression-eval on the real stack", () => {
  test("AC-3 given: ci-regression-eval creates the experiment regression-check", async () => {
    const created = await opikWithKey(application, keys[0], RD).post("/experiments", {
      dataset_name: "us-sa-05-dataset",
      name: "regression-check",
    });
    expect(created.status(), await created.text()).toBe(201);
    regressionCheckId = created.headers().location?.split("/").pop() ?? "";
    expect(regressionCheckId).toBeTruthy();
  });

  test("AC-2 li.na deletes it; every one of its keys is refused on the next call", async () => {
    for (const [index, key] of keys.entries()) {
      expect((await opikWithKey(application, key, RD).get("/prompts")).status(), `key ${index + 1} before`).toBe(200);
    }

    const page = await people["li.na"].newPage();
    await page.goto(`/${RD}/access`);
    await page.getByRole("tab", { name: /Service accounts|服务账号/ }).click();
    const row = page.getByRole("row").filter({ hasText: CI_REGRESSION_EVAL });
    await row.getByRole("button", { name: /^(删除|Delete)$/ }).click();
    const dialog = page.getByRole("dialog");
    await expect(dialog).toContainText(
      new RegExp(`(确定删除 ${CI_REGRESSION_EVAL} 吗？它的 \\d+ 把 Key 会立即失效。|Delete ${CI_REGRESSION_EVAL}\\?)`),
    );
    await dialog.getByRole("button", { name: /^(删除|Delete)$/ }).click();

    await expect(page.getByText(/服务账号已删除|Service account deleted/).first()).toBeVisible();
    await expect(page.getByRole("row").filter({ hasText: CI_REGRESSION_EVAL })).toHaveCount(0);
    await page.close();

    for (const [index, key] of keys.entries()) {
      expect((await opikWithKey(application, key, RD).get("/prompts")).status(), `key ${index + 1} after`).toBe(401);
      const write = await opikWithKey(application, key, RD).post("/experiments", {
        dataset_name: "us-sa-05-dataset",
        name: "us-sa-05-refused",
      });
      expect([401, 403], `key ${index + 1} writing after, got ${write.status()}`).toContain(write.status());
    }
  });

  test("AC-3 regression-check is still there and still shows ci-regression-eval as its creator", async () => {
    const experiment = await opik(people["li.na"].request, RD).get(`/experiments/${regressionCheckId}`);
    expect(experiment.status(), await experiment.text()).toBe(200);
    const body = await experiment.json();
    expect(body.name).toBe("regression-check");
    expect(body.created_by).toBe(CI_REGRESSION_EVAL);
  });

  test("AC-6 li.na can apply for ci-regression-eval again; it waits for approval with no key", async () => {
    const applied = await people["li.na"].request.post(`/enterprise-api/workspaces/${RD}/service-accounts`, {
      data: { name: CI_REGRESSION_EVAL, role: "Write", purpose: PURPOSE },
    });
    expect(applied.status(), await applied.text()).toBe(201);
    const body = await applied.json();
    expect(body.status).toBe("PENDING_APPROVAL");
    expect(body.keyCount).toBe(0);

    // Leave the name the way the next run (and the keys spec) expects: in effect, created by the platform admin.
    const withdrawn = await people["li.na"].request.delete(
      `/enterprise-api/workspaces/${RD}/service-accounts/${body.id}`,
    );
    expect(withdrawn.status()).toBe(204);
  });
});
