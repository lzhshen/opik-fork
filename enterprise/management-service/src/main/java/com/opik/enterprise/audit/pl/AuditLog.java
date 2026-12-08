package com.opik.enterprise.audit.pl;

import java.util.List;

/** The records a search found, newest first, and how many days records are kept (rules.md §7). */
public record AuditLog(List<AuditRecordView> records, int retentionDays) {
}
