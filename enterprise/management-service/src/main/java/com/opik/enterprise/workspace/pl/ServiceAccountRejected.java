package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/**
 * A platform admin rejected a service account application; the record is not kept, so this event is what is left of
 * it. {@code requestedBy}: the account of the workspace manager who applied. {@code comment}: the reviewer's note,
 * null when none was written.
 */
public record ServiceAccountRejected(String serviceAccountId, String serviceAccountName, String workspaceId,
        String workspaceName, String roleName, String requestedBy, String comment, String operatorAccount,
        String operatorName, Instant occurredAt) {
}
