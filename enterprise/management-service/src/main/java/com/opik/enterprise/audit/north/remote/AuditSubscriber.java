package com.opik.enterprise.audit.north.remote;

import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.north.local.AuditEntry;
import com.opik.enterprise.identity.pl.PlatformRoleChanged;
import com.opik.enterprise.identity.pl.SignInFailed;
import com.opik.enterprise.identity.pl.SignedIn;
import com.opik.enterprise.identity.pl.SignedOut;
import com.opik.enterprise.identity.pl.UserDeactivated;
import com.opik.enterprise.identity.pl.UserReactivated;
import com.opik.enterprise.workspace.pl.ApiKeyIssued;
import com.opik.enterprise.workspace.pl.ApiKeyRevoked;
import com.opik.enterprise.workspace.pl.CustomRoleCreated;
import com.opik.enterprise.workspace.pl.CustomRoleDeleted;
import com.opik.enterprise.workspace.pl.CustomRoleRevised;
import com.opik.enterprise.workspace.pl.ManagerAssigned;
import com.opik.enterprise.workspace.pl.ManagerRevoked;
import com.opik.enterprise.workspace.pl.MemberRemoved;
import com.opik.enterprise.workspace.pl.MemberRoleChanged;
import com.opik.enterprise.workspace.pl.MembersAdded;
import com.opik.enterprise.workspace.pl.ServiceAccountApproved;
import com.opik.enterprise.workspace.pl.ServiceAccountCreated;
import com.opik.enterprise.workspace.pl.ServiceAccountDeleted;
import com.opik.enterprise.workspace.pl.ServiceAccountRejected;
import com.opik.enterprise.workspace.pl.ServiceAccountRequested;
import com.opik.enterprise.workspace.pl.ServiceAccountWithdrawn;
import com.opik.enterprise.workspace.pl.WorkspaceArchived;
import com.opik.enterprise.workspace.pl.WorkspaceCreated;
import com.opik.enterprise.workspace.pl.WorkspaceRestored;
import com.opik.enterprise.shared.SourceIp;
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
    void on(SignedIn event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(SignInFailed event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(SignedOut event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(PlatformRoleChanged event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(UserDeactivated event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(UserReactivated event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(MembersAdded event) {
        AuditEntries.of(event).forEach(this::append);
    }

    @EventListener
    void on(MemberRoleChanged event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(MemberRemoved event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(ManagerAssigned event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(ManagerRevoked event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(CustomRoleCreated event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(CustomRoleRevised event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(CustomRoleDeleted event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(ServiceAccountRequested event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(ServiceAccountCreated event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(ServiceAccountApproved event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(ServiceAccountRejected event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(ServiceAccountWithdrawn event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(ServiceAccountDeleted event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(ApiKeyIssued event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(ApiKeyRevoked event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(WorkspaceCreated event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(WorkspaceArchived event) {
        append(AuditEntries.of(event));
    }

    @EventListener
    void on(WorkspaceRestored event) {
        append(AuditEntries.of(event));
    }

    private void append(AuditEntry entry) {
        audit.append(entry.from(SourceIp.ofCurrentRequest()));
    }
}
