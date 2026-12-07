package com.opik.enterprise.usage.south;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * fixtures.md's usage sample, anchored on yesterday: the last 30 days hold 2,870,112 spans for cs-chatbot, 1,102,330
 * for rd-agent-platform and 18,930 for risk-llm-eval; the platform had 150,976 spans yesterday, +8% on the day before;
 * the 90 days grow slowly and drop at weekends.
 */
class StubUsageSource implements UsageSource {

    private static final int HISTORY_DAYS = 90;
    private static final int RECENT_DAYS = 30;
    private static final long YESTERDAY = 150_976;
    private static final long DAY_BEFORE = 139_793;
    private static final String[] WORKSPACES = {"cs-chatbot", "rd-agent-platform", "risk-llm-eval"};
    private static final long[] RECENT = {2_870_112, 1_102_330, 18_930};

    private final Clock clock;

    StubUsageSource(Clock clock) {
        this.clock = clock;
    }

    @Override
    public List<WorkspaceDaySpans> spansOn(Collection<LocalDate> days) {
        LocalDate yesterday = LocalDate.now(clock).minusDays(1);
        long[][] sample = sample(yesterday);
        List<WorkspaceDaySpans> spans = new ArrayList<>();
        for (LocalDate day : days) {
            int ago = (int) (yesterday.toEpochDay() - day.toEpochDay()) + 1;
            if (ago < 1 || ago > HISTORY_DAYS) {
                continue;
            }
            for (int w = 0; w < WORKSPACES.length; w++) {
                spans.add(new WorkspaceDaySpans(WORKSPACES[w], day, sample[ago][w]));
            }
        }
        return spans;
    }

    /** {@code [daysAgo][workspace]} for daysAgo 1..90. */
    private static long[][] sample(LocalDate yesterday) {
        double[] shape = new double[HISTORY_DAYS + 1];
        for (int ago = 1; ago <= HISTORY_DAYS; ago++) {
            DayOfWeek day = yesterday.minusDays(ago - 1L).getDayOfWeek();
            boolean weekend = day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY;
            shape[ago] = YESTERDAY * (1 - 0.004 * (ago - 1)) * (weekend ? 0.72 : 1.0);
        }
        long recentTotal = 0;
        for (long workspace : RECENT) {
            recentTotal += workspace;
        }
        long rest = recentTotal - YESTERDAY - DAY_BEFORE;
        double restShape = 0;
        for (int ago = 3; ago <= RECENT_DAYS; ago++) {
            restShape += shape[ago];
        }
        double scale = rest / restShape;
        long[] total = new long[HISTORY_DAYS + 1];
        total[1] = YESTERDAY;
        total[2] = DAY_BEFORE;
        long restSoFar = 0;
        for (int ago = 3; ago <= HISTORY_DAYS; ago++) {
            total[ago] = Math.round(shape[ago] * scale);
            if (ago < RECENT_DAYS) {
                restSoFar += total[ago];
            }
        }
        total[RECENT_DAYS] = rest - restSoFar;

        long[][] sample = new long[HISTORY_DAYS + 1][WORKSPACES.length];
        long[] recentSoFar = new long[WORKSPACES.length];
        int last = WORKSPACES.length - 1;
        for (int ago = 1; ago <= HISTORY_DAYS; ago++) {
            long left = total[ago];
            for (int w = 0; w < last; w++) {
                sample[ago][w] = total[ago] * RECENT[w] / recentTotal;
                left -= sample[ago][w];
                if (ago <= RECENT_DAYS) {
                    recentSoFar[w] += sample[ago][w];
                }
            }
            sample[ago][last] = left;
        }
        // Rounding leftovers of the 30-day window go to its oldest day, so each workspace adds up exactly.
        for (int w = 0; w < last; w++) {
            long missing = RECENT[w] - recentSoFar[w];
            sample[RECENT_DAYS][w] += missing;
            sample[RECENT_DAYS][last] -= missing;
        }
        return sample;
    }
}
