package com.opik.enterprise.identity.pl;

import java.time.Instant;

/**
 * A platform admin granted or took back someone's platform role (US-USR-02); audit records it as "members and roles ·
 * change platform role · previous → new" (rule 7). Published inside the change's transaction.
 */
public record PlatformRoleChanged(String operatorAccount, String operatorName, String targetAccount,
        String targetName, String previousRole, String newRole, Instant at) {
}
