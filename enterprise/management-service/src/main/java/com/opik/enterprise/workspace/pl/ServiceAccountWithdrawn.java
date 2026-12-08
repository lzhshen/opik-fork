package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/** A workspace manager withdrew an application still waiting for approval; the record is not kept. */
public record ServiceAccountWithdrawn(String serviceAccountId, String serviceAccountName, String workspaceId,
        String workspaceName, String operatorAccount, String operatorName, Instant occurredAt) {
}
