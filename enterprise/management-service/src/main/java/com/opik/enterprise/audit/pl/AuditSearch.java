package com.opik.enterprise.audit.pl;

/**
 * What the platform admin narrows the audit log to; each field is null for "any". {@code keyword} is looked for in
 * the actor's name and account, the target, the action's Chinese or English name and the details.
 */
public record AuditSearch(AuditCategory category, String workspaceName, AuditResult result, String keyword) {

    public static final AuditSearch EVERYTHING = new AuditSearch(null, null, null, null);
}
