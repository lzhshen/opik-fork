import type zh from "../zh/adminUsers";

const adminUsers: Record<keyof typeof zh, string> = {
  intro:
    "Every employee who signs in appears here automatically. Access to data still requires being added to a workspace.",
  search: "Search users",
  nameAndAccount: "Name / Username",
  department: "Department",
  platformRole: "Platform role",
  workspaces: "Workspaces",
  lastSignIn: "Last sign-in",
  status: "Status",
  you: "You",
  platformAdmin: "Admin",
  member: "Member",
  allWorkspaces: "All",
  active: "Active",
  deactivated: "Deactivated",
  noUsers: "No users found",
  listUnavailable: "The user list could not be loaded. Please try again later.",
  deactivate: "Deactivate",
  reactivate: "Reactivate",
  deactivatedToast: "Deactivated. This user can no longer sign in.",
  reactivatedToast: "Reactivated",
  changeFailed: "The change did not go through. Refresh and try again.",
};

export default adminUsers;
