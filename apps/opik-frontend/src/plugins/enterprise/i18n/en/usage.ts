import type zh from "../zh/usage";

const usage: Record<keyof typeof zh, string> = {
  yesterdayCard: "Spans yesterday",
  changeVsDayBefore: "{change} vs. previous day",
  trendTitle: "Spans per day",
  trendChart: "Spans per day",
  trendTotal: "{total} in the last {days} days, all workspaces",
  range: "{days} days",
  showTable: "Table",
  hideTable: "Hide table",
  columnDate: "Date",
  columnSpans: "Spans",
  byWorkspaceTitle: "Usage by workspace",
  byWorkspaceHint:
    "Spans in the last 30 days, highest first. Click a workspace for details.",
  columnWorkspace: "Workspace",
  columnRecentSpans: "Spans, last 30 days",
  columnShare: "Share",
  columnManagers: "Managers",
  columnMembers: "Members",
  columnProjects: "Projects",
  columnServiceAccounts: "Service accounts",
  noManager: "No manager",
  nameSeparator: ", ",
  recentSpansCard: "Spans, last 30 days",
  noData: "No data",
};

export default usage;
