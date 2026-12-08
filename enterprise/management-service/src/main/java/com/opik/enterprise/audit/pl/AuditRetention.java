package com.opik.enterprise.audit.pl;

import java.util.Arrays;
import java.util.List;

/** How long audit records are kept (rules.md §7): one of four choices, 180 days unless the platform admin changes it. */
public enum AuditRetention {
    DAYS_90(90),
    DAYS_180(180),
    DAYS_365(365),
    DAYS_1095(1095);

    public static final AuditRetention DEFAULT = DAYS_180;

    private final int days;

    AuditRetention(int days) {
        this.days = days;
    }

    /** The choice keeping records this many days; throws {@link IllegalArgumentException} for any other number. */
    public static AuditRetention ofDays(int days) {
        return Arrays.stream(values()).filter(retention -> retention.days == days).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Audit records can be kept 90, 180, 365 or 1095 days, not "
                        + days));
    }

    /** The four choices' days, shortest first. */
    public static List<Integer> choices() {
        return Arrays.stream(values()).map(AuditRetention::days).toList();
    }

    public int days() {
        return days;
    }
}
