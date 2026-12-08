package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/** Someone changed a member's role in a workspace (US-MEM-03). */
public record MemberRoleChanged(String workspaceId, String workspaceName, String account, String memberName,
        String previousRoleId, String previousRoleName, String newRoleId, String newRoleName, String operatorAccount,
        String operatorName, Instant occurredAt) {
}
