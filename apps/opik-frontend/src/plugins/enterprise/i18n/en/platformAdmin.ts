import type zh from "../zh/platformAdmin";

const platformAdmin: Record<keyof typeof zh, string> = {
  goToWorkspace: "Go to workspace",
  adminConsole: "Admin console",
  manageWorkspaces: "Manage workspaces",
  manageMembers: "Manage members in the workspace →",
};

export default platformAdmin;
