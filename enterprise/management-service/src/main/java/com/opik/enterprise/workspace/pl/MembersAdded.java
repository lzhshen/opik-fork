package com.opik.enterprise.workspace.pl;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Someone put these accounts into a workspace with one shared role (US-MEM-02). */
public record MembersAdded(String workspaceId, String workspaceName, List<String> accounts, Map<String, String> names,
        String roleId, String roleName, String operatorAccount, String operatorName, Instant occurredAt) {

    public MembersAdded {
        accounts = List.copyOf(accounts);
        names = Map.copyOf(names);
    }
}
