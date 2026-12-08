package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/** A platform admin created a workspace, with its first manager when one was named (null otherwise). */
public record WorkspaceCreated(String workspaceId, String workspaceName, String firstManagerAccount,
        String firstManagerName, String operatorAccount, String operatorName, Instant occurredAt) {
}
