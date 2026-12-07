package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/**
 * One row of a service account list: its role ({@code roleName} is the English built-in name, Read or Write), purpose,
 * number of keys, when a key was last used (null when never), status ({@code PENDING_APPROVAL} or {@code ACTIVE}) and
 * who applied for it, by account and by name (the account when the name is not known). {@code workspaceArchived} is
 * true when its workspace is archived, so its keys are refused whatever its own status.
 */
public record ServiceAccountItem(String id, String name, String workspaceName, boolean workspaceArchived,
        String roleId, String roleName,
        String purpose, int keyCount, Instant lastUsedAt, String status, String requestedByAccount,
        String requestedByName) {
}
