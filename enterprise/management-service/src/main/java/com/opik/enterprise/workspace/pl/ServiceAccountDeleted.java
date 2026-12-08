package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/**
 * A workspace manager or a platform admin deleted a service account in effect; it and all its keys are gone, so none
 * of them is good for the next call. What it wrote into Opik stays.
 */
public record ServiceAccountDeleted(String serviceAccountId, String serviceAccountName, String workspaceId,
        String workspaceName, String operatorAccount, String operatorName, Instant occurredAt) {
}
