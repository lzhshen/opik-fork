import type zh from "../zh/workspaces";

const workspaces: Record<keyof typeof zh, string> = {
  create: "Create workspace",
  intro:
    "A workspace is the unit of data isolation and membership, usually one project team. Platform admins create workspaces and appoint managers; day-to-day membership is handled by the workspace managers. A workspace that is no longer used can be archived: members can no longer enter it, its data is kept, and it can be restored at any time.",
  name: "Name",
  managers: "Managers",
  members: "Members",
  projects: "Projects",
  serviceAccounts: "Service accounts",
  created: "Created",
  noManager: "No manager",
  archived: "Archived",
  listUnavailable:
    "The workspace list cannot be loaded right now. Try again later.",
  namePlaceholder: "e.g. rd-search-team",
  nameHelp:
    "Lowercase letters, numbers and dashes. Used in URLs and SDK configuration; cannot be changed later.",
  firstManager: "First manager (optional)",
  searchEmployees: "Search employees by name, username, or department",
  firstManagerHint:
    "You can skip this and add a manager later from the workspace's Members page.",
  noEmployees: "No employees found",
  directoryUnavailable: "The employee directory is temporarily unavailable",
  change: "Change",
  cancel: "Cancel",
  submit: "Create",
  invalidName: "Use at least 3 lowercase letters, numbers or dashes",
  nameTaken: "A workspace with this name already exists",
  firstManagerNotAdmissible:
    "The first manager must be an employee who is not a platform admin",
  createFailed: "The workspace could not be created. Try again later.",
  createdToast: "Workspace created",
  appointManager: "Appoint manager",
  appointManagerTitle: "Appoint manager · {workspace}",
  appointManagerIntro:
    "Managers look after the members, roles and service accounts of this workspace. A workspace can have several.",
  appointWillJoin: "Will be added to this workspace as a manager.",
  appointRoleChanges: "Already a member; role changes from {role} to Manage.",
  confirm: "Confirm",
  appointedToast: "{name} is now a manager of {workspace}",
  managerNotAdmissible:
    "A manager must be an employee who is not a platform admin",
  alreadyManager: "Already a manager of this workspace",
  workspaceArchived: "The workspace is archived; no manager can be appointed",
  appointFailed: "The manager could not be appointed. Try again later.",
};

export default workspaces;
