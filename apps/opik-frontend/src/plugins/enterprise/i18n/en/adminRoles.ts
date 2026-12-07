import type zh from "../zh/adminRoles";

const adminRoles: Record<keyof typeof zh, string> = {
  intro:
    "The four default roles are built in and cannot be changed or deleted. A custom role starts from a default role with permissions added or removed, and can then be assigned by any workspace manager. Permissions use Opik's own permission names, 41 in total.",
  rolesTable: "Roles",
  role: "Role",
  type: "Type",
  description: "Description",
  basedOn: "Based on",
  members: "Members",
  workspaces: "Workspaces",
  actions: "Actions",
  builtIn: "Default",
  custom: "Custom",
  duplicate: "Duplicate",
  listUnavailable: "The roles cannot be loaded right now. Please try again later.",
  Manage: "Full access. Manage members, settings and all resources.",
  Write: "Create projects, log traces, run experiments.",
  Annotate: "View data and add annotations / feedback.",
  Read: "View data, cannot make changes.",
};

export default adminRoles;
