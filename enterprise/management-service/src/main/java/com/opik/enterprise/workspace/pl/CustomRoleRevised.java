package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/** A platform admin saved changes to a custom role (US-ROLE-03); whoever holds it has the new permissions at once. */
public record CustomRoleRevised(String roleId, String roleName, String baseRoleId, String baseRoleName,
        String operatorAccount, String operatorName, Instant occurredAt) {
}
