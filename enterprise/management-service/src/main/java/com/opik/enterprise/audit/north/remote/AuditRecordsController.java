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
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The admin console's audit log (US-AUD-02): every record of the platform, for platform admins only. */
@RestController
class AuditRecordsController {

    private final AuditAppService audit;

    AuditRecordsController(AuditAppService audit) {
        this.audit = audit;
    }

    @GetMapping("/enterprise-api/audit-records")
    @PlatformAdminOnly
    AuditLogJson search(@RequestParam(required = false) AuditCategory category,
            @RequestParam(required = false) String workspace, @RequestParam(required = false) AuditResult result,
            @RequestParam(required = false) String q, @RequestParam(required = false) String range,
            @RequestParam(required = false) String zone) {
        return AuditLogJson.of(audit.search(new AuditSearch(category, workspace, result, q,
                range == null ? null : AuditTimeRange.of(range), zone == null ? null : ZoneId.of(zone))));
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
