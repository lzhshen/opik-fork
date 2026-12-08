package com.opik.enterprise.audit.north.local;

import com.opik.enterprise.audit.pl.AuditAction;
import com.opik.enterprise.audit.pl.AuditCategory;
import com.opik.enterprise.audit.pl.AuditRecordView;
import com.opik.enterprise.audit.pl.AuditResult;
import com.opik.enterprise.audit.south.AuditRecordMapper;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The audit trail (design §3.4): records are only ever appended. There is no way to change or delete one (rules.md
 * §7), so this service has neither.
 */
@Service
public class AuditAppService {

    private static final String RECORD_CODE_PREFIX = "AUD-";

    private final AuditRecordMapper records;

    AuditAppService(AuditRecordMapper records) {
        this.records = records;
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
