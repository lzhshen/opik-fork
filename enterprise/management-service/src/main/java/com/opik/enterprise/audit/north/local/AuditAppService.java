package com.opik.enterprise.audit.north.local;

import com.opik.enterprise.audit.pl.AuditAction;
import com.opik.enterprise.audit.pl.AuditCategory;
import com.opik.enterprise.audit.pl.AuditLog;
import com.opik.enterprise.audit.pl.AuditRecordView;
import com.opik.enterprise.audit.pl.AuditResult;
import com.opik.enterprise.audit.pl.AuditRetention;
import com.opik.enterprise.audit.pl.AuditSearch;
import com.opik.enterprise.audit.south.AuditRecordMapper;
import com.opik.enterprise.audit.south.AuditSettingMapper;
import com.opik.enterprise.shared.Operator;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The audit trail (design §3.4): records are only ever appended. There is no way to change or delete one (rules.md
 * §7), so this service has neither; only the daily purge clears records older than the retention (US-AUD-03).
 */
@Service
public class AuditAppService {

    private static final String RECORD_CODE_PREFIX = "AUD-";
    private static final String RETENTION_SETTING = "审计日志保留期";

    private final AuditRecordMapper records;
    private final AuditSettingMapper settings;
    private final Clock clock;

    AuditAppService(AuditRecordMapper records, AuditSettingMapper settings, Clock clock) {
        this.records = records;
        this.settings = settings;
        this.clock = clock;
    }

    /**
     * Appends one record. Joins the caller's transaction, so when it cannot be written the operation it records is
     * rolled back with it (ADR-0004).
     */
    @Transactional
    public void append(AuditEntry entry) {
        records.insert(new AuditRecordMapper.AuditRecordRow(null, entry.occurredAt(), entry.actorAccount(),
                entry.actorName(), entry.action().category().name(), entry.action().name(), blankToNull(entry.target()),
                blankToNull(entry.workspaceName()), blankToNull(entry.detail()), blankToNull(entry.sourceIp()),
                entry.result() == AuditResult.SUCCESS));
    }

    /** Every record, newest first. */
    @Transactional(readOnly = true)
    public List<AuditRecordView> listRecords() {
        return records.findAll().stream().map(AuditAppService::viewOf).toList();
    }

    /** The records the platform admin is looking for, newest first, with how long records are kept. */
    @Transactional(readOnly = true)
    public AuditLog search(AuditSearch search) {
        return new AuditLog(records.search(criteriaOf(search)).stream().map(AuditAppService::viewOf).toList(),
                getRetention().days());
    }

    /** {@code getRetention}: how long records are kept. */
    @Transactional(readOnly = true)
    public AuditRetention getRetention() {
        return retentionOf(settings.findRetentionDays());
    }

    /**
     * {@code changeRetention}: keeps records this long from now on, and records the change in the same transaction
     * (prototype {@code sf}: 修改平台设置 · 审计日志保留期 · "365 天"); {@code sourceIp} is where the operator asked from.
     */
    @Transactional
    public AuditRetention changeRetention(AuditRetention retention, Operator operator, String sourceIp) {
        settings.saveRetentionDays(retention.days());
        append(new AuditEntry(clock.instant(), operator.account(), operator.name(),
                AuditAction.PLATFORM_SETTINGS_CHANGED, RETENTION_SETTING, null, retention.days() + " 天", sourceIp,
                AuditResult.SUCCESS));
        return retention;
    }

    /**
     * {@code purgeExpiredRecords}: clears every record older than the retention counted back from now; a record
     * exactly that old stays. Records are otherwise never deleted (rules.md §7).
     */
    @Transactional
    public void purgeExpiredRecords() {
        records.deleteOccurredBefore(clock.instant().minus(Duration.ofDays(getRetention().days())));
    }

    private static AuditRetention retentionOf(Integer days) {
        return days == null ? AuditRetention.DEFAULT : AuditRetention.ofDays(days);
    }

    /**
     * {@code listWorkspaceRecords}: the workspace's own records, newest first, the {@code limit} newest when given
     * (platform-wide records carry no workspace, so they never show here).
     */
    @Transactional(readOnly = true)
    public List<AuditRecordView> listWorkspaceRecords(String workspaceName, Integer limit) {
        return records.findByWorkspace(workspaceName, limit).stream().map(AuditAppService::viewOf).toList();
    }

    private AuditRecordMapper.Criteria criteriaOf(AuditSearch search) {
        String keyword = blankToNull(search.keyword());
        return new AuditRecordMapper.Criteria(
                search.category() == null ? null : search.category().name(),
                blankToNull(search.workspaceName()),
                search.result() == null ? null : search.result() == AuditResult.SUCCESS,
                search.range() == null ? null
                        : search.range().since(search.zone() == null ? clock : clock.withZone(search.zone())),
                keyword == null ? null : "%" + escapeLike(keyword.strip()) + "%",
                keyword == null ? List.of() : actionsNamed(keyword.strip()));
    }

    /** The actions whose Chinese or English name contains the keyword, ignoring case. */
    private static List<String> actionsNamed(String keyword) {
        String needle = keyword.toLowerCase(Locale.ROOT);
        return Arrays.stream(AuditAction.values())
                .filter(action -> action.zh().toLowerCase(Locale.ROOT).contains(needle)
                        || action.en().toLowerCase(Locale.ROOT).contains(needle))
                .map(AuditAction::name)
                .toList();
    }

    private static String escapeLike(String keyword) {
        return keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private static AuditRecordView viewOf(AuditRecordMapper.AuditRecordRow row) {
        return new AuditRecordView(RECORD_CODE_PREFIX + row.seq(), row.occurredAt(), row.actorName(),
                row.actorAccount(), AuditCategory.valueOf(row.category()),
                AuditAction.valueOf(row.action()), row.target(), row.workspaceName(),
                row.detail(), row.sourceIp(), row.succeeded() ? AuditResult.SUCCESS
                        : AuditResult.FAILURE);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
