package com.opik.enterprise.audit.north.remote;

import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.pl.AuditAction;
import com.opik.enterprise.audit.pl.AuditCategory;
import com.opik.enterprise.audit.pl.AuditLog;
import com.opik.enterprise.audit.pl.AuditRecordView;
import com.opik.enterprise.audit.pl.AuditResult;
import com.opik.enterprise.audit.pl.AuditSearch;
import com.opik.enterprise.audit.pl.AuditTimeRange;
import com.opik.enterprise.shared.PlatformAdminOnly;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The admin console's audit log (US-AUD-02) and its export (US-AUD-03): every record of the platform, for platform
 * admins only.
 */
@RestController
class AuditRecordsController {

    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final AuditAppService audit;
    private final Clock clock;

    AuditRecordsController(AuditAppService audit, Clock clock) {
        this.audit = audit;
        this.clock = clock;
    }

    @GetMapping("/enterprise-api/audit-records")
    @PlatformAdminOnly
    AuditLogJson search(@RequestParam(required = false) AuditCategory category,
            @RequestParam(required = false) String workspace, @RequestParam(required = false) AuditResult result,
            @RequestParam(required = false) String q, @RequestParam(required = false) String range,
            @RequestParam(required = false) String zone) {
        return AuditLogJson.of(audit.search(searchOf(category, workspace, result, q, range, zone)));
    }

    /**
     * The same records as {@link #search} for the same conditions, as a CSV file to download (US-AUD-03); {@code lang}
     * {@code en} writes it in English, anything else in Chinese.
     */
    @GetMapping("/enterprise-api/audit-records/export")
    @PlatformAdminOnly
    ResponseEntity<String> export(@RequestParam(required = false) AuditCategory category,
            @RequestParam(required = false) String workspace, @RequestParam(required = false) AuditResult result,
            @RequestParam(required = false) String q, @RequestParam(required = false) String range,
            @RequestParam(required = false) String zone, @RequestParam(required = false) String lang) {
        AuditSearch search = searchOf(category, workspace, result, q, range, zone);
        ZoneId timeZone = search.zone() == null ? clock.getZone() : search.zone();
        String file = "audit-log-" + FILE_TIME.format(clock.instant().atZone(timeZone)) + ".csv";
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file).build()
                        .toString())
                .body(AuditCsv.of(audit.search(search).records(), timeZone, "en".equals(lang)));
    }

    private static AuditSearch searchOf(AuditCategory category, String workspace, AuditResult result, String q,
            String range, String zone) {
        return new AuditSearch(category, workspace, result, q, range == null ? null : AuditTimeRange.of(range),
                zone == null ? null : ZoneId.of(zone));
    }

    /** An unknown range or time zone. */
    @ExceptionHandler({IllegalArgumentException.class, DateTimeException.class})
    ResponseEntity<Map<String, String>> badQuery(RuntimeException e) {
        return ResponseEntity.badRequest().body(Map.of("code", "INVALID_AUDIT_QUERY", "message", e.getMessage()));
    }

    record AuditLogJson(List<RecordJson> records, int retentionDays) {

        static AuditLogJson of(AuditLog log) {
            return new AuditLogJson(log.records().stream().map(RecordJson::of).toList(), log.retentionDays());
        }
    }

    /** One record; the action carries its Chinese and English name, as there are too many to repeat in the page. */
    record RecordJson(String recordCode, Instant occurredAt, String actor, String actorAccount,
            AuditCategory category, ActionJson action, String target, String workspaceName, String detail,
            String sourceIp, AuditResult result) {

        static RecordJson of(AuditRecordView record) {
            AuditAction action = record.action();
            return new RecordJson(record.recordCode(), record.occurredAt(), record.actor(), record.actorAccount(),
                    record.category(), new ActionJson(action.name(), action.zh(), action.en()), record.target(),
                    record.workspaceName(), record.detail(), record.sourceIp(), record.result());
        }
    }

    record ActionJson(String code, String zh, String en) {
    }
}
