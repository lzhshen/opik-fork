import type zh from "../zh/workspaceSelector";

const workspaceSelector: Record<keyof typeof zh, string> = {
  workspace: "Workspace",
  switch: "Switch workspace",
  search: "Search workspace",
  noResults: "No workspaces found",
  pinned: "Pinned",
  recent: "Recently visited",
  others: "Other workspaces",
  pin: "Pin",
  unpin: "Unpin",
};

export default workspaceSelector;
