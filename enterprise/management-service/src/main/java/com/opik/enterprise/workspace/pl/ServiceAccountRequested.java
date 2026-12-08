package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/** A workspace manager applied for a service account; it waits for a platform admin. {@code roleName}: Read or Write. */
public record ServiceAccountRequested(String serviceAccountId, String serviceAccountName, String workspaceId,
        String workspaceName, String roleName, String purpose, String operatorAccount,
        String operatorName, Instant occurredAt) {
}
