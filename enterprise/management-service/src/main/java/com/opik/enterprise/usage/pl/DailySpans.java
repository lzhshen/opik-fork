package com.opik.enterprise.usage.pl;

import java.util.List;

/**
 * The platform's spans per day over the last {@code days} days up to yesterday, oldest first, with their total and
 * yesterday's number. When usage is not available only {@code available} and {@code days} are meaningful.
 */
public record DailySpans(boolean available, int days, Long total, Yesterday yesterday, List<Point> points) {

    public static DailySpans unavailable(int days) {
        return new DailySpans(false, days, null, null, List.of());
    }

    public record Point(String date, long spans) {
    }

    /** Yesterday's spans and how they compare with the day before, in whole percent (null with nothing to compare). */
    public record Yesterday(long spans, Integer changePercent) {
    }
}
