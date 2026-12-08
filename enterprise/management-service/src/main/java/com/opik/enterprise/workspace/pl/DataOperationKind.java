package com.opik.enterprise.workspace.pl;

import java.util.Arrays;
import java.util.Optional;

/**
 * What a data operation deletes: one per delete permission of the catalog (opik-permission-mapping.md §1). Only
 * deleting is a data operation; viewing and exporting are not recorded (open-questions.md Q4).
 */
public enum DataOperationKind {
    TRACES("trace_delete"),
    PROJECT("project_delete"),
    DASHBOARD("dashboard_delete"),
    GENERATIVE_UI("generative_ui_delete"),
    PROMPT("prompt_delete"),
    OPTIMIZATION_RUN("optimization_run_delete"),
    DATASET("dataset_delete"),
    ANNOTATION_QUEUE("annotation_queue_delete");

    private final String permissionName;

    DataOperationKind(String permissionName) {
        this.permissionName = permissionName;
    }

    /** The data operation a request needing this permission is; empty when the permission deletes nothing. */
    public static Optional<DataOperationKind> needing(String permissionName) {
        return Arrays.stream(values()).filter(kind -> kind.permissionName.equals(permissionName)).findFirst();
    }
}
