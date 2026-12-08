package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/**
 * A platform admin appointed a manager of a workspace. {@code previousRoleId} is the role the person held there
 * before, or null when they newly joined (rule 7: "old role → Manage" or "newly joined").
 */
public record ManagerAssigned(String workspaceId, String workspaceName, String managerAccount,
        String managerName, String previousRoleId, String previousRoleName, String operatorAccount,
        String operatorName, Instant occurredAt) {
}
