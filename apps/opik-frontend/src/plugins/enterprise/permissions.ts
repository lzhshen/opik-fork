import { Permissions } from "@/types/permissions";

// opik-permission-mapping.md §6: which permission name turns each of Opik's page switches on. `playground_use` is
// the only name behind two switches; names without a switch (queue view/annotate, generative UI, members, service
// accounts) change nothing on Opik's own pages.
const SWITCH_SOURCES: Record<keyof Permissions, string> = {
  canViewProjectData: "project_data_view",
  canCreateProjects: "project_create",
  canDeleteProjects: "project_delete",
  canLogTraceSpanThread: "trace_span_thread_log",
  canAnnotateTraceSpanThread: "trace_span_thread_annotate",
  canDeleteTraces: "trace_delete",
  canViewDashboards: "dashboard_view",
  canCreateDashboards: "dashboard_create",
  canEditDashboards: "dashboard_edit",
  canDeleteDashboards: "dashboard_delete",
  canViewPrompts: "prompt_view",
  canCreatePrompts: "prompt_create",
  canEditPrompts: "prompt_edit",
  canDeletePrompts: "prompt_delete",
  canViewDatasets: "dataset_view",
  canCreateDatasets: "dataset_create",
  canEditDatasets: "dataset_edit",
  canDeleteDatasets: "dataset_delete",
  canViewExperiments: "experiment_view",
  canCreateExperiments: "experiment_create",
  canCreateAnnotationQueues: "annotation_queue_create",
  canEditAnnotationQueues: "annotation_queue_edit",
  canDeleteAnnotationQueues: "annotation_queue_delete",
  canViewOptimizationRuns: "optimization_run_view",
  canUseOptimizationStudio: "optimization_studio_use",
  canDeleteOptimizationRuns: "optimization_run_delete",
  canUsePlayground: "playground_use",
  canViewAgentPlayground: "playground_use",
  canViewOnlineEvaluationRules: "online_evaluation_rule_view",
  canUpdateOnlineEvaluationRules: "online_evaluation_rule_update",
  canViewAlerts: "alert_view",
  canUpdateAlerts: "alert_update",
  canConfigureWorkspaceSettings: "workspace_settings_configure",
  canUpdateAIProviders: "ai_provider_update",
};

/** Opik's page switches for someone holding these permission names in the workspace (`getMyPermissions`). */
export const toOpikPermissions = (
  permissions: readonly string[],
): Permissions =>
  Object.fromEntries(
    Object.entries(SWITCH_SOURCES).map(([name, source]) => [
      name,
      permissions.includes(source),
    ]),
  ) as unknown as Permissions;
