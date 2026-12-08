package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/** A platform admin deleted a custom role nobody held any more (US-ROLE-03). */
public record CustomRoleDeleted(String roleId, String roleName, String baseRoleId, String baseRoleName,
        String operatorAccount, String operatorName, Instant occurredAt) {
}
