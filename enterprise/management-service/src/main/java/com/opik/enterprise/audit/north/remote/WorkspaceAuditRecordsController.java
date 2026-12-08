package com.opik.enterprise.audit.north.remote;

import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.pl.AuditAction;
import com.opik.enterprise.audit.pl.AuditCategory;
import com.opik.enterprise.audit.pl.AuditRecordView;
import com.opik.enterprise.audit.pl.AuditResult;
import com.opik.enterprise.shared.WorkspaceManagerOnly;
import java.time.Instant;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * A workspace's activity log (US-AUD-04): access management's tab, and the recent activity of the overview and of
 * the admin console's workspace detail. Never carries the source IP (rules.md §7).
 */
@RestController
class WorkspaceAuditRecordsController {

    private final AuditAppService audit;

    WorkspaceAuditRecordsController(AuditAppService audit) {
        this.audit = audit;
    }

    @GetMapping("/enterprise-api/workspaces/{workspaceName}/audit-records")
    @WorkspaceManagerOnly
    WorkspaceLogJson list(@PathVariable String workspaceName, @RequestParam(required = false) Integer limit) {
        return new WorkspaceLogJson(audit.listWorkspaceRecords(workspaceName, limit).stream()
                .map(RecordJson::of).toList());
    }

    record WorkspaceLogJson(List<RecordJson> records) {
    }

    /** One record with every field of rules.md §7 but the source IP. */
    record RecordJson(String recordCode, Instant occurredAt, String actor, String actorAccount,
            AuditCategory category, AuditRecordsController.ActionJson action, String target, String workspaceName,
            String detail, AuditResult result) {

        static RecordJson of(AuditRecordView record) {
            AuditAction action = record.action();
            return new RecordJson(record.recordCode(), record.occurredAt(), record.actor(), record.actorAccount(),
                    record.category(), new AuditRecordsController.ActionJson(action.name(), action.zh(), action.en()),
                    record.target(), record.workspaceName(), record.detail(), record.result());
        }
    }
}
