import type zh from "../zh/adminConsole";

const adminConsole: Record<keyof typeof zh, string> = {
  title: "Admin console",
  overview: "Overview",
  workspaces: "Workspaces",
  users: "Users",
  roles: "Roles & permissions",
  serviceAccounts: "Service accounts",
  audit: "Audit log",
  settings: "Settings",
};

export default adminConsole;
