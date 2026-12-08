package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/**
 * A platform admin took Manage away from a manager of a workspace, who stays a member with Write (rule 7: "Manage →
 * Write"). It may have been the last manager.
 */
public record ManagerRevoked(String workspaceId, String workspaceName, String managerAccount, String managerName,
        String operatorAccount, String operatorName, Instant occurredAt) {
}
