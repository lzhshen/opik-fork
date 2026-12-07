import type zh from "../zh/adminConsole";

const adminConsole: Record<keyof typeof zh, string> = {
  title: "Admin console",
  overview: "Overview",
  workspaces: "Workspaces",
  serviceAccounts: "Service accounts",
};

export default adminConsole;
