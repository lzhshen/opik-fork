package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/** A platform admin archived a workspace: nobody can enter it and its service account keys stop working. */
public record WorkspaceArchived(String workspaceId, String workspaceName, String operatorAccount,
        String operatorName, Instant occurredAt) {
}
