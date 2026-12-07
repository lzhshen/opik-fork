import type zh from "../zh/navigation";

const navigation: Record<keyof typeof zh, string> = {
  workspace: "Workspace",
  platformAdmin: "Platform admin",
  overview: "Overview",
  projects: "Projects",
  dashboards: "Dashboards",
  configuration: "Configuration",
  access: "Access management",
  backToWorkspace: "Back to workspace",
  project: "Project",
  home: "Home",
  observability: "Observability",
  development: "Development",
  evaluation: "Evaluation",
  production: "Production",
  logs: "Logs",
  prompts: "Prompt library",
  agentPlayground: "Agent playground",
  playground: "Prompt playground",
  optimizations: "Optimization runs",
  testSuites: "Test suites",
  datasets: "Datasets",
  experiments: "Experiments",
  annotationQueues: "Annotation queues",
  onlineEvaluation: "Online evaluation",
  alerts: "Alerts",
};

export default navigation;
