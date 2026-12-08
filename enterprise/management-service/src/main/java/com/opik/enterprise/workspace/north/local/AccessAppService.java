package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.AccessDecision;
import com.opik.enterprise.workspace.domain.Decision;
import com.opik.enterprise.workspace.domain.KeyRefusal;
import com.opik.enterprise.workspace.domain.Requirement;
import com.opik.enterprise.workspace.domain.Subject;
import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.domain.serviceaccount.ApiKey;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccount;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.pl.OperationAuthorization;
import com.opik.enterprise.workspace.pl.CallbackAuthorization;
import com.opik.enterprise.workspace.pl.DataOperationJudged;
import com.opik.enterprise.workspace.pl.DataOperationKind;
import com.opik.enterprise.workspace.pl.KeyAccessDenied;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import com.opik.enterprise.workspace.south.port.ServiceAccountRepository;
import com.opik.enterprise.workspace.south.port.SessionResolver;
import com.opik.enterprise.workspace.south.port.WorkspaceRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Fetches who is asking and the workspace, and hands both to {@link AccessDecision}. */
@Service
public class AccessAppService {

    private static final Logger log = LoggerFactory.getLogger(AccessAppService.class);
    /** "Last used" is kept to the minute (design §3.2.3), so a key's use is written at most once a minute. */
    private static final Duration LAST_USED_PRECISION = Duration.ofMinutes(1);

    private final SessionResolver sessions;
    private final WorkspaceRepository workspaces;
    private final ServiceAccountRepository serviceAccounts;
    private final AccessDecision accessDecision;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    AccessAppService(SessionResolver sessions, WorkspaceRepository workspaces, ServiceAccountRepository serviceAccounts,
            RoleRepository roles, ApplicationEventPublisher events, Clock clock) {
        this.sessions = sessions;
        this.workspaces = workspaces;
        this.serviceAccounts = serviceAccounts;
        this.accessDecision = new AccessDecision(roles);
        this.events = events;
        this.clock = clock;
    }

    /** May the holder of this session make a request needing this, in this workspace. */
    @Transactional(readOnly = true)
    public CallbackAuthorization authorizeSession(String sessionToken, String workspaceName, Requirement requirement) {
        return authorize(sessions.resolve(sessionToken), workspaceName, requirement);
    }

    /**
     * Opik's session callback: may the holder of this session make the request to {@code path} needing this, in this
     * workspace. A request deleting data publishes {@link DataOperationJudged}, allowed or not, which audit records
     * without holding up the answer (ADR-0004); {@code sourceIp} is where the callback came from.
     */
    @Transactional(readOnly = true)
    public CallbackAuthorization authorizeSession(String sessionToken, String workspaceName, String path,
            Requirement requirement, String sourceIp) {
        Subject subject = sessions.resolve(sessionToken);
        CallbackAuthorization authorization = authorize(subject, workspaceName, requirement);
        judged(subject, workspaceName, path, requirement, authorization, sourceIp);
        return authorization;
    }

    /**
     * Opik's API-key callback: may the holder of this key make a request needing this, in this workspace. Only a key
     * of a service account in effect counts; it acts under the service account's name. Never leaves this context.
     * A refusal publishes {@link KeyAccessDenied} and a request deleting data {@link DataOperationJudged} for the
     * audit trail, which records them without holding up the answer (ADR-0004); {@code sourceIp} is where the
     * callback came from.
     */
    public CallbackAuthorization authorizeApiKey(String secret, String workspaceName, String path,
            Requirement requirement, String sourceIp) {
        String digest = secret == null || secret.isBlank() ? null : ApiKey.digestOf(secret);
        Optional<ServiceAccount> holder = digest == null ? Optional.empty() : serviceAccounts.findByKeyDigest(digest);
        Optional<ApiKey> key = holder.flatMap(serviceAccount -> serviceAccount.keyFor(secret));
        Subject subject = key.isPresent() ? Subject.serviceAccount(holder.get()) : Subject.unauthenticated();
        CallbackAuthorization authorization = authorize(subject, workspaceName, requirement);
        if (authorization.outcome() == CallbackAuthorization.Outcome.ALLOWED) {
            recordUse(key.get());
        } else {
            refused(key.isPresent() ? holder : Optional.empty(), digest, workspaceName, sourceIp);
        }
        judged(subject, workspaceName, path, requirement, authorization, sourceIp);
        return authorization;
    }

    /**
     * Only for the audit trail: a request deleting data by someone known, allowed or not, is published; failing to
     * publish is logged and never changes the answer (ADR-0004). Viewing and exporting are not recorded (Q4).
     */
    private void judged(Subject subject, String workspaceName, String path, Requirement requirement,
            CallbackAuthorization authorization, String sourceIp) {
        if (!subject.isAuthenticated()) {
            return;
        }
        try {
            dataOperation(requirement).ifPresent(operation -> events.publishEvent(new DataOperationJudged(
                    subject.isServiceAccount() ? null : subject.account(), subject.name(), operation,
                    workspaceName, path, authorization.outcome() == CallbackAuthorization.Outcome.ALLOWED,
                    sourceIp, clock.instant())));
        } catch (RuntimeException e) {
            log.error("Could not publish a data operation in workspace {}", workspaceName, e);
        }
    }

    private static Optional<DataOperationKind> dataOperation(Requirement requirement) {
        if (!(requirement instanceof Requirement.Permissions needed)) {
            return Optional.empty();
        }
        return needed.permissions().stream().sorted().map(Permission::permissionName)
                .map(DataOperationKind::needing).flatMap(Optional::stream).findFirst();
    }

    private void refused(Optional<ServiceAccount> holder, String digest, String workspaceName, String sourceIp) {
        String holderName;
        KeyRefusal refusal;
        if (holder.isPresent()) {
            holderName = holder.get().name();
            refusal = KeyRefusal.of(holder.get(), Optional.ofNullable(workspaceName).flatMap(workspaces::findByName));
        } else {
            holderName = digest == null ? null : serviceAccounts.findDeletedKeyHolder(digest).orElse(null);
            refusal = holderName == null ? KeyRefusal.INVALID_KEY : KeyRefusal.DELETED_KEY;
        }
        events.publishEvent(new KeyAccessDenied(holderName, workspaceName, refusal.name(), sourceIp,
                clock.instant()));
    }

    /** Only a statistic: failing to write it is logged and never holds up the application's call. */
    private void recordUse(ApiKey key) {
        Instant now = clock.instant();
        try {
            serviceAccounts.recordKeyUsed(key.id(), now, now.minus(LAST_USED_PRECISION));
        } catch (RuntimeException e) {
            log.warn("Could not record the last use of key {}", key.prefix(), e);
        }
    }

    private CallbackAuthorization authorize(Subject subject, String workspaceName, Requirement requirement) {
        Optional<Workspace> workspace = subject.isAuthenticated() && workspaceName != null
                ? workspaces.findByName(workspaceName)
                : Optional.empty();
        Decision decision = accessDecision.decide(subject, requirement, workspace);
        return switch (decision.outcome()) {
            case ALLOWED -> new CallbackAuthorization(CallbackAuthorization.Outcome.ALLOWED, subject.account(),
                    workspace.orElseThrow().id(), workspace.orElseThrow().name().value(), decision.reason());
            case UNAUTHENTICATED -> new CallbackAuthorization(CallbackAuthorization.Outcome.UNAUTHENTICATED, null, null,
                    null, decision.reason());
            case FORBIDDEN -> new CallbackAuthorization(CallbackAuthorization.Outcome.FORBIDDEN, null, null, null,
                    decision.reason());
        };
    }

    /** {@code authorizeOperation}: may the holder of this session call an entry point declaring this requirement. */
    @Transactional(readOnly = true)
    public OperationAuthorization authorizeOperation(String sessionToken, Requirement requirement) {
        Subject subject = sessions.resolve(sessionToken);
        return toOperationAuthorization(subject, accessDecision.decide(subject, requirement, Optional.empty()));
    }

    /**
     * {@code authorizeOperation} for an entry point about one workspace: may the holder of this session call it, in
     * this workspace. The session is resolved and the workspace read once, in one transaction.
     */
    @Transactional(readOnly = true)
    public OperationAuthorization authorizeOperation(String sessionToken, String workspaceName,
            Requirement requirement) {
        Subject subject = sessions.resolve(sessionToken);
        Optional<Workspace> workspace = subject.isAuthenticated() && workspaceName != null
                ? workspaces.findByName(workspaceName)
                : Optional.empty();
        return toOperationAuthorization(subject, accessDecision.decide(subject, requirement, workspace));
    }

    private static OperationAuthorization toOperationAuthorization(Subject subject, Decision decision) {
        return switch (decision.outcome()) {
            case ALLOWED -> new OperationAuthorization(OperationAuthorization.Outcome.ALLOWED, subject.account(),
                    subject.countsAsManager());
            case UNAUTHENTICATED -> new OperationAuthorization(OperationAuthorization.Outcome.UNAUTHENTICATED, null,
                    false);
            case FORBIDDEN -> new OperationAuthorization(OperationAuthorization.Outcome.FORBIDDEN, null, false);
        };
    }
}
