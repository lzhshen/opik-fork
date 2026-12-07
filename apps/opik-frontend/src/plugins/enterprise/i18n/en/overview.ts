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
};

export default overview;
