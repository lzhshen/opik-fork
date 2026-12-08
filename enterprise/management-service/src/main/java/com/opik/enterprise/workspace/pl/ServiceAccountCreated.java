package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/** A platform admin created a service account, in effect at once. {@code roleName}: Read or Write. */
public record ServiceAccountCreated(String serviceAccountId, String serviceAccountName, String workspaceId,
        String workspaceName, String roleName, String purpose, String operatorAccount,
        String operatorName, Instant occurredAt) {
}
