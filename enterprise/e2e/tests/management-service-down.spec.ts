import { expect, test } from "@playwright/test";

import { PROJECTS_API, compose, expectNoProjects, serviceHealth } from "../lib/stack";

// AC-3 · 管理服务不可用时不放行
test.describe("AC-3 nothing gets through while the management service is down", () => {
  test.describe.configure({ mode: "serial" });

  test.beforeAll(() => {
    compose("stop", "management-service");
  });

  test.afterAll(() => {
    compose("up", "-d", "--wait", "management-service");
  });

  test("the management service is stopped", () => {
    expect(serviceHealth()["management-service"]).toBe("exited");
  });

  const credentials: Array<[string, Record<string, string>]> = [
    ["an API key", { Authorization: "any-api-key", "Comet-Workspace": "any-ws" }],
    ["an API key for the default workspace", { Authorization: "any-api-key", "Comet-Workspace": "default" }],
    ["a session cookie", { Cookie: "sessionToken=any-session", "Comet-Workspace": "any-ws" }],
  ];

  for (const [scenario, headers] of credentials) {
    test(`listing projects with ${scenario} fails and returns no project`, async ({ request }) => {
      const response = await request.get(PROJECTS_API, { headers });

      expect(response.ok(), `status ${response.status()}`).toBe(false);
      await expectNoProjects(response);
    });
  }
});
