package com.opik.enterprise.audit.pl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** US-AUD-02 AC-4 (Seam 2): where each time range starts, counted in whole days back from today, without Spring. */
class AuditTimeRangeTest {

    private static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");

    @ParameterizedTest(name = "{0} at {1} starts {2}")
    @CsvSource({
            "today, 2026-12-02T02:00:00Z, 2026-12-01T16:00:00Z",
            "7d,    2026-12-02T02:00:00Z, 2026-11-25T16:00:00Z",
            "30d,   2026-12-02T02:00:00Z, 2026-11-02T16:00:00Z",
            "today, 2026-12-01T16:00:00Z, 2026-12-01T16:00:00Z",
            "7d,    2026-12-01T15:59:59Z, 2026-11-24T16:00:00Z"})
    void eachRangeStartsAtMidnightOfItsFirstDayInBeijing(String code, Instant now, Instant since) {
        assertThat(AuditTimeRange.of(code).since(Clock.fixed(now, BEIJING))).isEqualTo(since);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "90d", "TODAY", "custom"})
    void anyOtherRangeIsUnknown(String code) {
        assertThatThrownBy(() -> AuditTimeRange.of(code)).isInstanceOf(IllegalArgumentException.class);
    }
}
