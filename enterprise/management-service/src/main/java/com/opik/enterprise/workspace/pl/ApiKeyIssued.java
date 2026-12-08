package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/** A key was issued to a service account in effect; only its prefix is told, never its secret. */
public record ApiKeyIssued(String apiKeyId, String prefix, String serviceAccountId, String serviceAccountName,
        String workspaceId, String workspaceName, String operatorAccount, String operatorName, Instant occurredAt) {
}
