package com.opik.enterprise.audit.pl;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;

/** The audit log's time ranges (prototype {@code aAudit()}): whole days counted back from today, today included. */
public enum AuditTimeRange {
    TODAY("today", 1),
    LAST_7_DAYS("7d", 7),
    LAST_30_DAYS("30d", 30);

    private final String code;
    private final int days;

    AuditTimeRange(String code, int days) {
        this.code = code;
        this.days = days;
    }

    /** The range a query parameter names; throws {@link IllegalArgumentException} for any other. */
    public static AuditTimeRange of(String code) {
        return Arrays.stream(values()).filter(range -> range.code.equals(code)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown time range: " + code));
    }

    /** Midnight of the range's first day, in the clock's time zone: for 7 days on 2026-12-02, 2026-11-26 00:00. */
    public Instant since(Clock clock) {
        return LocalDate.now(clock).minusDays(days - 1L).atStartOfDay(clock.getZone()).toInstant();
    }
}
