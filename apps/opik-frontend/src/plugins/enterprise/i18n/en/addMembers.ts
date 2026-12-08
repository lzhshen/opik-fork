import type zh from "../zh/addMembers";

const addMembers: Record<keyof typeof zh, string> = {
  open: "Add members",
  title: "Add members to {workspace}",
  searchPlaceholder: "Search employees by name, username, or department",
  noEmployees: "No employees found",
  directoryUnavailable:
    "The employee directory is temporarily unavailable. Please try again later.",
  alreadyMember: "Member · {role}",
  platformAdmin: "Platform admin",
  neverSignedIn: "Never signed in",
  role: "Workspace role",
  describeManage: "Full access. Manage members, settings and all resources.",
  describeWrite: "Create projects, log traces, run experiments.",
  describeAnnotate: "View data and add annotations / feedback.",
  customRolesGroup: "Custom roles",
  describeRead: "View data, cannot make changes.",
  submitNone: "Add members",
  submitOne: "Add 1 member",
  submitMany: "Add {count} members",
  cancel: "Cancel",
  addedToast: "Added {count} member(s) as {role}",
  refusedAlreadyMember:
    "Someone you picked is already a member. Nobody was added.",
  refusedNotAdmissible:
    "Platform admins and people outside the employee directory cannot be added. Nobody was added.",
  addFailed: "Could not add members. Please try again later.",
};

export default addMembers;
