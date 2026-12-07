import type zh from "../zh/adminConsole";

const adminConsole: Record<keyof typeof zh, string> = {
  title: "Admin console",
  workspaces: "Workspaces",
  serviceAccounts: "Service accounts",
};

export default adminConsole;
