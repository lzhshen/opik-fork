package com.opik.enterprise.workspace.domain.role;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The permission-name catalog (opik-permission-mapping.md §1): Opik's 38 {@code WorkspaceUserPermission} names used
 * as they are, plus the management service's own 5. 43 names, 41 in use. A name outside this catalog is never
 * granted to anyone.
 */
public enum Permission {

    PROJECT_DATA_VIEW("project_data_view", Group.OBSERVABILITY),
    PROJECT_CREATE("project_create", Group.OBSERVABILITY),
    PROJECT_DELETE("project_delete", Group.OBSERVABILITY),
    TRACE_SPAN_THREAD_LOG("trace_span_thread_log", Group.OBSERVABILITY),
    TRACE_SPAN_THREAD_ANNOTATE("trace_span_thread_annotate", Group.OBSERVABILITY),
    TRACE_DELETE("trace_delete", Group.OBSERVABILITY),
    DASHBOARD_VIEW("dashboard_view", Group.OBSERVABILITY),
    DASHBOARD_CREATE("dashboard_create", Group.OBSERVABILITY),
    DASHBOARD_EDIT("dashboard_edit", Group.OBSERVABILITY),
    DASHBOARD_DELETE("dashboard_delete", Group.OBSERVABILITY),
    GENERATIVE_UI_VIEW("generative_ui_view", Group.OBSERVABILITY),
    GENERATIVE_UI_CREATE("generative_ui_create", Group.OBSERVABILITY),
    GENERATIVE_UI_EDIT("generative_ui_edit", Group.OBSERVABILITY),
    GENERATIVE_UI_DELETE("generative_ui_delete", Group.OBSERVABILITY),

    PROMPT_VIEW("prompt_view", Group.DEVELOPMENT),
    PROMPT_CREATE("prompt_create", Group.DEVELOPMENT),
    PROMPT_EDIT("prompt_edit", Group.DEVELOPMENT),
    PROMPT_DELETE("prompt_delete", Group.DEVELOPMENT),
    PLAYGROUND_USE("playground_use", Group.DEVELOPMENT, true),
    OPTIMIZATION_RUN_VIEW("optimization_run_view", Group.DEVELOPMENT),
    OPTIMIZATION_STUDIO_USE("optimization_studio_use", Group.DEVELOPMENT),
    OPTIMIZATION_RUN_DELETE("optimization_run_delete", Group.DEVELOPMENT),

    DATASET_VIEW("dataset_view", Group.EVALUATION),
    DATASET_CREATE("dataset_create", Group.EVALUATION),
    DATASET_EDIT("dataset_edit", Group.EVALUATION),
    DATASET_DELETE("dataset_delete", Group.EVALUATION),
    EXPERIMENT_VIEW("experiment_view", Group.EVALUATION),
    EXPERIMENT_CREATE("experiment_create", Group.EVALUATION),
    ANNOTATION_QUEUE_VIEW("annotation_queue_view", Group.EVALUATION),
    ANNOTATION_QUEUE_CREATE("annotation_queue_create", Group.EVALUATION),
    ANNOTATION_QUEUE_EDIT("annotation_queue_edit", Group.EVALUATION),
    ANNOTATION_QUEUE_DELETE("annotation_queue_delete", Group.EVALUATION),
    ANNOTATION_QUEUE_ANNOTATE("annotation_queue_annotate", Group.EVALUATION),

    ONLINE_EVALUATION_RULE_VIEW("online_evaluation_rule_view", Group.PRODUCTION, true),
    ONLINE_EVALUATION_RULE_UPDATE("online_evaluation_rule_update", Group.PRODUCTION),
    ALERT_VIEW("alert_view", Group.PRODUCTION, true),
    ALERT_UPDATE("alert_update", Group.PRODUCTION),

    WORKSPACE_SETTINGS_CONFIGURE("workspace_settings_configure", Group.WORKSPACE_MANAGEMENT),
    AI_PROVIDER_UPDATE("ai_provider_update", Group.WORKSPACE_MANAGEMENT),
    MEMBER_MANAGE("member_manage", Group.WORKSPACE_MANAGEMENT, true),
    SERVICE_ACCOUNT_MANAGE("service_account_manage", Group.WORKSPACE_MANAGEMENT, true),

    /** In the catalog but not enabled: read-time redaction is not switched on this release. */
    ORIGINAL_DATA_VIEW("original_data_view", Group.NOT_ENABLED),
    /** In the catalog but not enabled: no Opik 2.4.0 endpoint declares it. */
    ANNOTATION_QUEUE_RESULTS_EXPORT("annotation_queue_results_export", Group.NOT_ENABLED);

    private static final Map<String, Permission> BY_NAME = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(Permission::permissionName, Function.identity()));

    private static final List<Permission> IN_USE = Arrays.stream(values()).filter(Permission::enabled).toList();

    private final String permissionName;
    private final Group group;
    private final boolean own;

    Permission(String permissionName, Group group) {
        this(permissionName, group, false);
    }

    Permission(String permissionName, Group group, boolean own) {
        this.permissionName = permissionName;
        this.group = group;
        this.own = own;
    }

    /** The 41 names in use, group by group in the order rules.md §1 lists them. */
    public static List<Permission> inUse() {
        return IN_USE;
    }

    /** The catalog entry for a permission name exactly as Opik sends it; empty when the name is not in the catalog. */
    public static Optional<Permission> named(String permissionName) {
        return Optional.ofNullable(BY_NAME.get(permissionName));
    }

    public String permissionName() {
        return permissionName;
    }

    public Group group() {
        return group;
    }

    /** One of the five names the management service adds (marked * in rules.md §1); the Opik backend has no such name. */
    public boolean own() {
        return own;
    }

    /** One of the four "workspace management" names that only Manage holds. */
    public boolean managementOnly() {
        return group == Group.WORKSPACE_MANAGEMENT;
    }

    /** Whether any role may hold it at all; the two not-enabled names are granted to nobody. */
    public boolean enabled() {
        return group != Group.NOT_ENABLED;
    }

    /** A view permission: the names Read holds. */
    boolean isView() {
        return permissionName.endsWith("_view");
    }

    /** Where a name is listed in the permission matrix; the two names not enabled are listed nowhere. */
    public enum Group {
        OBSERVABILITY, DEVELOPMENT, EVALUATION, PRODUCTION, WORKSPACE_MANAGEMENT, NOT_ENABLED
    }
}
