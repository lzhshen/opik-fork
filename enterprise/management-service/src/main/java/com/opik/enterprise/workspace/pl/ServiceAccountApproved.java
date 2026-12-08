package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/**
 * A platform admin approved a service account application; it is in effect, still with no key. {@code roleName}: Read
 * or Write. {@code requestedBy}: the account of the workspace manager who applied. {@code comment}: the reviewer's
 * note, null when none was written.
 */
public record ServiceAccountApproved(String serviceAccountId, String serviceAccountName, String workspaceId,
        String workspaceName, String roleName, String requestedBy, String comment, String operatorAccount,
        String operatorName, Instant occurredAt) {
}
