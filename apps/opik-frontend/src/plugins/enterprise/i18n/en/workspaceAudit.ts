import type zh from "../zh/workspaceAudit";

const workspaceAudit: Record<keyof typeof zh, string> = {
  tab: "Activity log",
  callout:
    "Member, role and service account changes and sensitive data operations in this workspace. Click a row for details.",
  recentActivity: "Recent activity",
  allActivity: "All activity →",
};

export default workspaceAudit;
