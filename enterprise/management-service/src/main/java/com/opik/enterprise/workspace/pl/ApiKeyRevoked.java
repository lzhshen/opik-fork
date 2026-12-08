package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/** A key of a service account was deleted; whoever held it can no longer use it. */
public record ApiKeyRevoked(String apiKeyId, String prefix, String serviceAccountId, String serviceAccountName,
        String workspaceId, String workspaceName, String operatorAccount, String operatorName, Instant occurredAt) {
}
