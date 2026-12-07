import type zh from "../zh/adminOverview";

const adminOverview: Record<keyof typeof zh, string> = {
  toDo: "To do",
  nothingToDo: "Nothing needs attention",
  pendingTag: "Pending",
  pendingRequests: "{count} service account request(s) waiting",
  attentionTag: "Attention",
  workspacesWithoutManager: "{count} workspace(s) without a manager: {names}",
  nameSeparator: ", ",
  workspacesCard: "Workspaces",
  archivedWorkspaces: "{count} archived",
  usersCard: "Users",
  activeUsers: "{count} active in last 7 days",
  serviceAccountsCard: "Service accounts",
  pendingServiceAccounts: "{count} pending",
  review: "Review",
};

export default adminOverview;
