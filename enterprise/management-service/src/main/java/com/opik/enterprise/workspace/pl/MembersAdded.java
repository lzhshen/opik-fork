package com.opik.enterprise.workspace.pl;

import java.time.Instant;
import java.util.List;

/** Someone put these accounts into a workspace with one shared role (US-MEM-02). */
public record MembersAdded(String workspaceId, String workspaceName, List<String> accounts, String roleId,
        String operatorAccount, Instant occurredAt) {

    public MembersAdded {
        accounts = List.copyOf(accounts);
    }
}
