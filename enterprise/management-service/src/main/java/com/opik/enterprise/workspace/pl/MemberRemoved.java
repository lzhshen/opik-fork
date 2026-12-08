package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/** Someone took a member out of a workspace; what the member created there is kept (US-MEM-03). */
public record MemberRemoved(String workspaceId, String workspaceName, String account, String memberName,
        String operatorAccount, String operatorName, Instant occurredAt) {
}
