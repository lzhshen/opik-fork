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
  edit: "Edit",
  duplicate: "Duplicate",
  listUnavailable:
    "The roles cannot be loaded right now. Please try again later.",
  Manage: "Full access. Manage members, settings and all resources.",
  Write: "Create projects, log traces, run experiments.",
  Annotate: "View data and add annotations / feedback.",
  Read: "View data, cannot make changes.",
  matrix: "Permission matrix",
  permission: "Permission",
  count: "Count",
  note: 'Names marked * are added by the management service and do not exist in the Opik backend. Reading traces, spans and threads has no permission of its own: any workspace member can. "View online evaluation rules" and "View alerts" only control page visibility.',
  OBSERVABILITY: "Observability",
  DEVELOPMENT: "Development",
  EVALUATION: "Evaluation",
  PRODUCTION: "Production",
  WORKSPACE_MANAGEMENT: "Workspace administration",
};

export default adminRoles;
