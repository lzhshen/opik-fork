package com.opik.enterprise.workspace.domain.workspace;

/** A workspace is never deleted, only archived and restored. */
public enum WorkspaceStatus {
    ACTIVE, ARCHIVED
}
