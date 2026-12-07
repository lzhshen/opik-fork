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
};

export default overview;
