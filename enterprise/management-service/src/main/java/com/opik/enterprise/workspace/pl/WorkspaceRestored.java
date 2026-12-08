package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/** A platform admin restored an archived workspace: its members and service account keys work again. */
public record WorkspaceRestored(String workspaceId, String workspaceName, String operatorAccount,
        String operatorName, Instant occurredAt) {
}
