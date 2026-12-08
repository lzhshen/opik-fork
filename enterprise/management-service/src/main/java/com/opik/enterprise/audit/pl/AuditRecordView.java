package com.opik.enterprise.audit.pl;

import java.time.Instant;

/**
 * One audit record with the fields of rules.md §7. {@code recordCode} reads {@code AUD-<n>}; {@code actor} is the
 * person's name or the service account's name ({@code 未知} for a key nobody holds); {@code target},
 * {@code workspaceName}, {@code detail} and {@code sourceIp} are null when there is none.
 */
public record AuditRecordView(String recordCode, Instant occurredAt, String actor, String actorAccount,
        AuditCategory category, AuditAction action, String target, String workspaceName, String detail,
        String sourceIp, AuditResult result) {
}
