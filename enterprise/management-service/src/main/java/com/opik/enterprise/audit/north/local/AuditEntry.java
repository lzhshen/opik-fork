package com.opik.enterprise.audit.north.local;

import com.opik.enterprise.audit.pl.AuditAction;
import com.opik.enterprise.audit.pl.AuditResult;
import java.time.Instant;

/**
 * What one audit record says, before it gets its number. {@code actorAccount} is null for a key nobody holds;
 * {@code target}, {@code workspaceName}, {@code detail} and {@code sourceIp} are null when there is none.
 */
public record AuditEntry(Instant occurredAt, String actorAccount, String actorName, AuditAction action, String target,
        String workspaceName, String detail, String sourceIp, AuditResult result) {

    /** The same entry, seen coming from this address. */
    public AuditEntry from(String ip) {
        return new AuditEntry(occurredAt, actorAccount, actorName, action, target, workspaceName, detail, ip, result);
    }
}
