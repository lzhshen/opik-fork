package com.opik.enterprise.audit.north.remote;

import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.pl.AuditRetention;
import com.opik.enterprise.shared.Operator;
import com.opik.enterprise.shared.PlatformAdminOnly;
import com.opik.enterprise.shared.SourceIp;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** The settings page's audit log retention (US-AUD-03): one of four choices, for platform admins only. */
@RestController
@PlatformAdminOnly
class AuditRetentionController {

    private final AuditAppService audit;

    AuditRetentionController(AuditAppService audit) {
        this.audit = audit;
    }

    @GetMapping("/enterprise-api/settings/audit-retention")
    RetentionJson retention() {
        return RetentionJson.of(audit.getRetention());
    }

    @PutMapping("/enterprise-api/settings/audit-retention")
    RetentionJson changeRetention(@RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator,
            @RequestBody ChangeRetention change) {
        if (change.retentionDays() == null) {
            throw new IllegalArgumentException("retentionDays is required");
        }
        return RetentionJson.of(audit.changeRetention(AuditRetention.ofDays(change.retentionDays()), operator,
                SourceIp.ofCurrentRequest()));
    }

    /** A number of days that is not one of the four choices. */
    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, String>> notAChoice(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of("code", "INVALID_AUDIT_RETENTION", "message", e.getMessage()));
    }

    record ChangeRetention(Integer retentionDays) {
    }

    record RetentionJson(int retentionDays, List<Integer> options) {

        static RetentionJson of(AuditRetention retention) {
            return new RetentionJson(retention.days(), AuditRetention.choices());
        }
    }
}
