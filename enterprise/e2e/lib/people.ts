import { type APIRequestContext, type Browser, type BrowserContext, expect } from "@playwright/test";

import { compose } from "./stack";

export const RD = "rd-agent-platform";
export const CS = "cs-chatbot";

type Role = "manage" | "write" | "annotate" | "read";

// fixtures.md: who is in which workspace with which role (the first manager is set when the workspace is created).
const WORKSPACES: Array<{ name: string; firstManager: string; members: Array<[string, Role]> }> = [
  { name: RD, firstManager: "li.na", members: [["wang.lei", "write"], ["liu.yang", "read"]] },
  { name: CS, firstManager: "zhou.ting", members: [["li.na", "write"], ["chen.jing", "annotate"]] },
];

/** A browser of its own for this person, signed in through the stub identity source like a real login. */
export const signedInAs = async (browser: Browser, account: string): Promise<BrowserContext> => {
  const context = await browser.newContext({ baseURL: process.env.OPIK_BASE_URL });
  const response = await context.request.get(`/enterprise-api/auth/sign-in?account=${encodeURIComponent(account)}`);
  expect(response.ok(), `sign-in of ${account}`).toBe(true);
  const me = await context.request.get("/enterprise-api/auth/me");
  expect(me.status(), `session of ${account}`).toBe(200);
  return context;
};

/**
 * Seeds fixtures.md's rd-agent-platform and cs-chatbot: created by the platform admin through the management
 * service, the other members put straight into its table (adding members arrives with a later story).
 */
export const seedWorkspaces = async (browser: Browser) => {
  const admin = await signedInAs(browser, "zhang.wei");
  for (const workspace of WORKSPACES) {
    const created = await admin.request.post("/enterprise-api/workspaces", {
      data: { name: workspace.name, firstManagerAccount: workspace.firstManager },
    });
    expect([201, 409], `creating ${workspace.name}: ${await created.text()}`).toContain(created.status());
    for (const [account, role] of workspace.members) {
      compose(
        "exec",
        "-T",
        "mysql",
        "mysql",
        "-uroot",
        "-popik",
        "opik_enterprise",
        "-e",
        "INSERT IGNORE INTO workspace_member (workspace_id, account, role_id) " +
          `SELECT id, '${account}', '${role}' FROM workspace WHERE name = '${workspace.name}'`,
      );
    }
  }
  await admin.close();
};

/** Opik's API for one workspace, as the person signed in on `request` sends it. */
export const opik = (request: APIRequestContext, workspace: string) => {
  const headers = { "Comet-Workspace": workspace };
  const url = (path: string) => `/api/v1/private${path}`;
  return {
    get: (path: string) => request.get(url(path), { headers }),
    post: (path: string, data: unknown) => request.post(url(path), { headers, data }),
    put: (path: string, data: unknown) => request.put(url(path), { headers, data }),
    delete: (path: string) => request.delete(url(path), { headers }),
  };
};
