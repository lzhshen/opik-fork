package com.opik.enterprise.usage.north.local;

import com.opik.enterprise.usage.pl.DailySpans;
import com.opik.enterprise.usage.pl.OneWorkspaceUsage;
import com.opik.enterprise.usage.pl.WorkspaceUsage;
import com.opik.enterprise.usage.south.DailyUsageMapper;
import com.opik.enterprise.usage.south.UsageSource;
import com.opik.enterprise.usage.south.UsageSourceUnavailableException;
import com.opik.enterprise.usage.south.WorkspaceDaySpans;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Usage (design §3.5): collects the spans per workspace per day into the usage table once a day, and answers the
 * trend and the per-workspace numbers from that table. Usage counts as available while the table holds any day of the
 * window asked about; the pages show "no data" otherwise.
 */
@Service
public class UsageAppService {

    /** How far back a collection fills missing days. */
    public static final int HISTORY_DAYS = 90;
    /** The per-workspace numbers cover this many days. */
    public static final int RECENT_DAYS = 30;
    private static final Set<Integer> TREND_RANGES = Set.of(7, 30, 90);
    private static final Logger log = LoggerFactory.getLogger(UsageAppService.class);

    private final DailyUsageMapper usage;
    private final UsageSource source;
    private final Clock clock;

    UsageAppService(DailyUsageMapper usage, UsageSource source, Clock clock) {
        this.usage = usage;
        this.source = source;
        this.clock = clock;
    }

    /**
     * Fetches every day of the last 90 up to yesterday that the table does not hold yet and stores a row per workspace
     * per day. When the source cannot answer nothing is stored; the next collection asks for those days again.
     */
    @Transactional
    public void collectDailySpans() {
        LocalDate yesterday = yesterday();
        LocalDate from = yesterday.minusDays(HISTORY_DAYS - 1L);
        Set<LocalDate> held = new HashSet<>(usage.daysWithData(from, yesterday));
        List<LocalDate> missing = from.datesUntil(yesterday.plusDays(1)).filter(day -> !held.contains(day)).toList();
        if (missing.isEmpty()) {
            return;
        }
        List<WorkspaceDaySpans> fetched;
        try {
            fetched = source.spansOn(missing);
        } catch (UsageSourceUnavailableException e) {
            log.warn("Usage not collected for {} missing day(s), will retry next time: {}", missing.size(),
                    e.getMessage());
            return;
        }
        Set<LocalDate> asked = Set.copyOf(missing);
        List<WorkspaceDaySpans> rows = fetched.stream().filter(row -> asked.contains(row.date())).toList();
        if (!rows.isEmpty()) {
            usage.save(rows);
        }
    }

    /** {@code getDailySpans}: the platform's spans per day over the last {@code days} days (7, 30 or 90). */
    @Transactional(readOnly = true)
    public DailySpans dailySpans(int days) {
        if (!TREND_RANGES.contains(days)) {
            throw new UnsupportedRangeException(days);
        }
        LocalDate yesterday = yesterday();
        LocalDate from = yesterday.minusDays(days - 1L);
        Map<LocalDate, Long> perDay = usage.spansPerDay(from, yesterday).stream()
                .collect(Collectors.toMap(DailyUsageMapper.DaySpans::date, DailyUsageMapper.DaySpans::spans));
        if (perDay.isEmpty()) {
            return DailySpans.unavailable(days);
        }
        List<DailySpans.Point> points = new ArrayList<>(days);
        long total = 0;
        for (LocalDate day = from; !day.isAfter(yesterday); day = day.plusDays(1)) {
            long spans = perDay.getOrDefault(day, 0L);
            points.add(new DailySpans.Point(day.toString(), spans));
            total += spans;
        }
        long last = perDay.getOrDefault(yesterday, 0L);
        long before = perDay.getOrDefault(yesterday.minusDays(1), 0L);
        Integer change = before == 0 ? null : (int) Math.round((last - before) * 100.0 / before);
        return new DailySpans(true, days, total, new DailySpans.Yesterday(last, change), points);
    }

    /** {@code getWorkspaceUsage} for the platform: every workspace's last 30 days, highest first, with its share. */
    @Transactional(readOnly = true)
    public WorkspaceUsage workspaceUsage() {
        List<DailyUsageMapper.WorkspaceSpans> perWorkspace = recentSpansPerWorkspace();
        if (perWorkspace.isEmpty()) {
            return WorkspaceUsage.unavailable();
        }
        long total = perWorkspace.stream().mapToLong(DailyUsageMapper.WorkspaceSpans::spans).sum();
        return new WorkspaceUsage(true, perWorkspace.stream()
                .map(row -> new WorkspaceUsage.Row(row.workspace(), row.spans(), share(row.spans(), total)))
                .toList());
    }

    /** {@code getWorkspaceUsage} for one workspace: its spans in the last 30 days (0 when it had none). */
    @Transactional(readOnly = true)
    public OneWorkspaceUsage workspaceUsage(String workspace) {
        List<DailyUsageMapper.WorkspaceSpans> perWorkspace = recentSpansPerWorkspace();
        if (perWorkspace.isEmpty()) {
            return new OneWorkspaceUsage(false, workspace, null);
        }
        long spans = perWorkspace.stream().filter(row -> row.workspace().equals(workspace))
                .mapToLong(DailyUsageMapper.WorkspaceSpans::spans).sum();
        return new OneWorkspaceUsage(true, workspace, spans);
    }

    private List<DailyUsageMapper.WorkspaceSpans> recentSpansPerWorkspace() {
        LocalDate yesterday = yesterday();
        return usage.spansPerWorkspace(yesterday.minusDays(RECENT_DAYS - 1L), yesterday);
    }

    /** One decimal, as the page shows it. */
    private static double share(long spans, long total) {
        return total == 0 ? 0 : Math.round(spans * 1000.0 / total) / 10.0;
    }

    private LocalDate yesterday() {
        return LocalDate.now(clock).minusDays(1);
    }
}
