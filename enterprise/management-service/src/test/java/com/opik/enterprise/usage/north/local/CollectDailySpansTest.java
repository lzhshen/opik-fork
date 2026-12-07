package com.opik.enterprise.usage.north.local;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.usage.pl.DailySpans;
import com.opik.enterprise.usage.south.UsageSource;
import com.opik.enterprise.usage.south.UsageSourceUnavailableException;
import com.opik.enterprise.usage.south.WorkspaceDaySpans;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Design §3.5 {@code collectDailySpans}: fills every missing day of the last 90 from CAP-USAGE, once per workspace and
 * day; stores nothing when the source cannot answer and fills those days on a later run. Real MySQL; only the usage
 * source is a scripted stand-in.
 */
@SpringBootTest
@Import({MySqlTestcontainer.class, CollectDailySpansTest.Scripted.class})
class CollectDailySpansTest {

    @Autowired
    UsageAppService usage;

    @Autowired
    ScriptedUsageSource source;

    @Autowired
    JdbcTemplate jdbc;

    LocalDate yesterday;

    @BeforeEach
    void emptyTable() {
        jdbc.update("DELETE FROM workspace_daily_usage");
        source.reset();
        yesterday = LocalDate.now(ZoneOffset.UTC).minusDays(1);
    }

    @Test
    void theFirstRunFillsTheLast90DaysAndTheTrendReadsThem() {
        usage.collectDailySpans();

        assertThat(source.asked).hasSize(1);
        assertThat(source.asked.get(0)).hasSize(90).contains(yesterday, yesterday.minusDays(89));
        assertThat(rows()).isEqualTo(90 * 2);
        DailySpans trend = usage.dailySpans(90);
        assertThat(trend.available()).isTrue();
        assertThat(trend.points()).hasSize(90).allSatisfy(point -> assertThat(point.spans()).isEqualTo(30));
    }

    @Test
    void runningAgainAddsNothingAndAsksForNothing() {
        usage.collectDailySpans();
        usage.collectDailySpans();

        assertThat(source.asked).hasSize(1);
        assertThat(rows()).isEqualTo(90 * 2);
    }

    @Test
    void onlyTheMissingDaysAreAskedFor() {
        jdbc.update("INSERT INTO workspace_daily_usage (workspace_name, usage_date, span_count)"
                + " SELECT 'cs-chatbot', DATE_SUB(?, INTERVAL n DAY), 5 FROM"
                + " (SELECT 2 AS n UNION SELECT 3 UNION SELECT 4) days", yesterday);

        usage.collectDailySpans();

        assertThat(source.asked.get(0)).hasSize(87).doesNotContain(yesterday.minusDays(2), yesterday.minusDays(4));
        assertThat(usage.dailySpans(7).points().get(4).spans()).isEqualTo(5);
    }

    @Test
    void whenTheSourceIsUnavailableNothingIsStoredAndALaterRunCatchesUp() {
        source.unavailable = true;

        assertThatCode(usage::collectDailySpans).doesNotThrowAnyException();
        assertThat(rows()).isZero();
        assertThat(usage.dailySpans(30).available()).isFalse();

        source.unavailable = false;
        usage.collectDailySpans();

        assertThat(rows()).isEqualTo(90 * 2);
        assertThat(usage.dailySpans(30).available()).isTrue();
    }

    private int rows() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM workspace_daily_usage", Integer.class);
    }

    /** CAP-USAGE stand-in: 10 spans for cs-chatbot and 20 for rd-agent-platform every day, or unavailable. */
    static class ScriptedUsageSource implements UsageSource {

        final List<List<LocalDate>> asked = new ArrayList<>();
        volatile boolean unavailable;

        void reset() {
            asked.clear();
            unavailable = false;
        }

        @Override
        public List<WorkspaceDaySpans> spansOn(Collection<LocalDate> days) {
            if (unavailable) {
                throw new UsageSourceUnavailableException("scripted");
            }
            asked.add(List.copyOf(days));
            return days.stream()
                    .flatMap(day -> java.util.stream.Stream.of(new WorkspaceDaySpans("cs-chatbot", day, 10),
                            new WorkspaceDaySpans("rd-agent-platform", day, 20)))
                    .toList();
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Scripted {

        @Bean
        @Primary
        ScriptedUsageSource scriptedUsageSource() {
            return new ScriptedUsageSource();
        }
    }
}
