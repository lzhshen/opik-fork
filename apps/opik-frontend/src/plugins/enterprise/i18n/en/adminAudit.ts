import type zh from "../zh/adminAudit";

const adminAudit: Record<keyof typeof zh, string> = {
  intro:
    "Records who did what, to what, and when. Read and export only; entries cannot be changed or deleted. Kept for {days} days.",
  search: "Search actor, target, or action",
  allCategories: "All categories",
  allWorkspaces: "All workspaces",
  allResults: "All results",
  categoryFilter: "Category",
  workspaceFilter: "Workspace",
  resultFilter: "Result",
  rangeFilter: "Time range",
  last30Days: "Last 30 days",
  last7Days: "Last 7 days",
  today: "Today",
  count: "{n} records",
  time: "Time",
  actor: "Actor",
  category: "Category",
  action: "Action",
  target: "Target",
  workspace: "Workspace",
  details: "Details",
  sourceIp: "Source IP",
  result: "Result",
  recordId: "Record ID",
  success: "OK",
  failure: "Failed",
  noRecords: "No matching records",
  unavailable:
    "The audit log cannot be loaded right now. Please try again later.",
  dialogTitle: "Audit record",
  done: "Done",
  AUTH: "Sign-in",
  MEMBER: "Members & roles",
  SERVICE_ACCOUNT: "Service accounts & keys",
  WORKSPACE: "Workspaces",
  SETTINGS: "Platform settings",
  DATA: "Data operations",
};

export default adminAudit;
