import { type Browser, expect } from "@playwright/test";

import { opik, seedWorkspaces, signedInAs } from "./people";
import { compose } from "./stack";

export const SEARCH_TEAM = "rd-search-team";
export const AGENT_CHAT = "agent-chat";

/** People 场景一 brings in: they start with no workspace and, but for 赵敏, have never signed in (fixtures.md). */
const NEWCOMERS = ["zhao.min", "gao.peng", "he.fang"];

const sql = (statement: string) =>
  compose(
    "exec", "-T", "mysql",
    "mysql", "-uroot", "-popik", "--default-character-set=utf8mb4", "opik_enterprise", "-e", statement,
  );

/** Opik data left in rd-search-team by an earlier run, removed by the platform admin who can manage every workspace. */
const emptySearchTeam = async (browser: Browser) => {
  const admin = await signedInAs(browser, "zhang.wei");
  const api = opik(admin.request, SEARCH_TEAM);
  const projects = await api.get("/projects?size=100");
  if (projects.ok()) {
    for (const project of (await projects.json()).content ?? []) {
      const deleted = await api.delete(`/projects/${project.id}`);
      expect(deleted.status(), `removing ${project.name} from ${SEARCH_TEAM}`).toBe(204);
    }
  }
  await admin.close();
};

/**
 * Puts the stack back where 场景一 starts, whatever an earlier run left (AC-4): fixtures.md's rd-agent-platform and
 * cs-chatbot with their members, no rd-search-team (a workspace cannot be deleted through the product, so its rows go),
 * the newcomers without a workspace or a sign-in, and 何芳 in the employee directory.
 */
export const resetOnboardingFixture = async (browser: Browser) => {
  await seedWorkspaces(browser);
  await emptySearchTeam(browser);
  const newcomers = NEWCOMERS.map((account) => `'${account}'`).join(", ");
  const searchTeam = `SELECT id FROM workspace WHERE name = '${SEARCH_TEAM}'`;
  sql(
    [
      "DELETE k FROM service_account_api_key k JOIN service_account a ON a.id = k.service_account_id " +
        `WHERE a.workspace_id IN (${searchTeam})`,
      `DELETE FROM service_account WHERE workspace_id IN (${searchTeam})`,
      `DELETE FROM workspace_member WHERE workspace_id IN (${searchTeam})`,
      `DELETE FROM workspace WHERE name = '${SEARCH_TEAM}'`,
      `DELETE FROM workspace_member WHERE account IN (${newcomers})`,
      `DELETE FROM identity_session WHERE account IN (${newcomers})`,
      `DELETE FROM identity_user WHERE account IN (${newcomers})`,
      "INSERT INTO identity_directory_employee (account, name, department) VALUES ('he.fang', '何芳', '测试部') " +
        "ON DUPLICATE KEY UPDATE name = VALUES(name), department = VALUES(department)",
    ].join("; "),
  );
};
