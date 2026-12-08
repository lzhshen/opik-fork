package com.opik.enterprise.audit.north.remote;

import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.north.local.AuditEntry;
import com.opik.enterprise.shared.SourceIp;
import com.opik.enterprise.workspace.pl.CustomRoleCreated;
import com.opik.enterprise.workspace.pl.MemberRoleChanged;
import com.opik.enterprise.workspace.pl.ServiceAccountRejected;
import com.opik.enterprise.workspace.pl.ServiceAccountRequested;
import com.opik.enterprise.workspace.pl.WorkspaceArchived;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Records management operations and sign-in events (design §3.4). Each arrives on the emitter's thread inside its
 * transaction, so a record that cannot be written rolls the operation back (ADR-0004); the source address is read
 * from the request being served.
 */
@Component
class AuditSubscriber {

    private final AuditAppService audit;

    AuditSubscriber(AuditAppService audit) {
        this.audit = audit;
    }

    @EventListener
    void on(MemberRoleChanged event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(CustomRoleCreated event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(ServiceAccountRequested event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(ServiceAccountRejected event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(WorkspaceArchived event) {
        append(AuditEntries.of(event));
    }

    private void append(AuditEntry entry) {
        audit.append(entry.from(SourceIp.ofCurrentRequest()));
    }
}
