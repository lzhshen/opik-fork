import { type Browser } from "@playwright/test";

import { RD, seedWorkspaces } from "./people";
import { managementSql } from "./stack";

export const AGENT_CHAT_DEV = "agent-chat-dev";

/**
 * Puts the stack back where 场景二 starts, whatever an earlier run (or US-ING-01) left: fixtures.md's rd-agent-platform
 * and cs-chatbot with their members, and no agent-chat-dev in rd-agent-platform yet. A service account in effect cannot
 * be deleted through the product in this release, so its rows and its keys' rows go.
 */
export const resetAppIngestionFixture = async (browser: Browser) => {
  await seedWorkspaces(browser);
  const agentChatDev = `SELECT a.id FROM service_account a JOIN workspace w ON w.id = a.workspace_id WHERE w.name = '${RD}' AND a.name = '${AGENT_CHAT_DEV}'`;
  managementSql(
    [
      `DELETE FROM service_account_api_key WHERE service_account_id IN (SELECT id FROM (${agentChatDev}) leftover)`,
      `DELETE FROM service_account WHERE id IN (SELECT id FROM (${agentChatDev}) leftover)`,
    ].join("; "),
  );
};
