package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/** A platform admin created a custom role (US-ROLE-02), from scratch or as a copy. */
public record CustomRoleCreated(String roleId, String roleName, String baseRoleId, String baseRoleName,
        String operatorAccount, String operatorName, Instant occurredAt) {
}
