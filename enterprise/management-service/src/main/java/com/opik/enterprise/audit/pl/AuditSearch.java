package com.opik.enterprise.audit.pl;

/** What the platform admin narrows the audit log to; every field may be null for "any". */
public record AuditSearch() {

    public static final AuditSearch EVERYTHING = new AuditSearch();
}
