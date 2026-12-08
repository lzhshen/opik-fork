package com.opik.enterprise.audit.pl;

import java.time.ZoneId;

/**
 * What the platform admin narrows the audit log to; each field is null for "any". {@code keyword} is looked for in
 * the actor's name and account, the target, the action's Chinese or English name and the details. {@code range} counts
 * its days in {@code zone} (the browser's), or else in the service's.
 */
public record AuditSearch(AuditCategory category, String workspaceName, AuditResult result, String keyword,
        AuditTimeRange range, ZoneId zone) {
}
