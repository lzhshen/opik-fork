import type zh from "../zh/access";

const access: Record<keyof typeof zh, string> = {
  title: "Access management",
  subtitle: "Manage which people and applications can access this workspace.",
  membersTab: "Members ({count})",
  callout:
    "Members can access all projects in this workspace according to their role. Platform admins always have full access and are not listed here.",
  searchPlaceholder: "Search by name, department, or role",
  columnName: "Name / Username",
  columnDepartment: "Department",
  columnJoined: "Joined",
  columnRole: "Workspace role",
  you: "You",
  neverSignedIn: "Never signed in",
  noMembers: "No members found",
  noAccess: "You do not have permission to manage this workspace's members.",
};

export default access;
