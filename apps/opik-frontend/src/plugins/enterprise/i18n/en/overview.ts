import type zh from "../zh/overview";

const overview: Record<keyof typeof zh, string> = {
  title: "Overview",
  projectCount: "Projects",
  memberCount: "Members",
  createdAt: "Created",
  projects: "Projects ({count})",
  allProjects: "All projects →",
  name: "Name",
  traces: "Traces",
  lastUpdated: "Last updated",
  noProjects: "No projects yet",
  myRole: "My role",
  roleManage: "Full access. Manage members, settings and all resources.",
  roleWrite: "Create projects, log traces, run experiments.",
  roleAnnotate: "View data and add annotations / feedback.",
  roleRead: "View data, cannot make changes.",
  contactManagers:
    "Need more access or want to add a colleague? Contact a manager of this workspace:",
  noManagers: "No manager yet. Contact a platform admin",
  serviceAccountCount: "Service accounts",
  members: "Members ({count})",
  manageMembers: "Manage members →",
  membersOfRole: "{count}",
  noMembers: "No members yet",
  serviceAccounts: "Service accounts",
  manageServiceAccounts: "Manage service accounts →",
  toDo: "To do",
  inReview: "In review",
  pendingApplications:
    "{count} service account request(s) waiting for a platform admin: {names}",
  view: "View",
  namesSeparator: ", ",
  note: "Note",
  neverSignedIn: "{count} member(s) have never signed in: {names}",
};

export default overview;
