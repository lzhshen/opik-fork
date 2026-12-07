package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.AccessDecision;
import com.opik.enterprise.workspace.domain.Decision;
import com.opik.enterprise.workspace.domain.Requirement;
import com.opik.enterprise.workspace.domain.Subject;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.pl.OperationAuthorization;
import com.opik.enterprise.workspace.pl.SessionAuthorization;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import com.opik.enterprise.workspace.south.port.SessionResolver;
import com.opik.enterprise.workspace.south.port.WorkspaceRepository;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Fetches who is asking and the workspace, and hands both to {@link AccessDecision}. */
@Service
public class AccessAppService {

    private final SessionResolver sessions;
    private final WorkspaceRepository workspaces;
    private final AccessDecision accessDecision;

    AccessAppService(SessionResolver sessions, WorkspaceRepository workspaces, RoleRepository roles) {
        this.sessions = sessions;
        this.workspaces = workspaces;
        this.accessDecision = new AccessDecision(roles);
    }

    /** Opik's session callback: may the holder of this session make a request needing this, in this workspace. */
    @Transactional(readOnly = true)
    public SessionAuthorization authorizeSession(String sessionToken, String workspaceName, Requirement requirement) {
        Subject subject = sessions.resolve(sessionToken);
        Optional<Workspace> workspace = subject.isAuthenticated() && workspaceName != null
                ? workspaces.findByName(workspaceName)
                : Optional.empty();
        Decision decision = accessDecision.decide(subject, requirement, workspace);
        return switch (decision.outcome()) {
            case ALLOWED -> new SessionAuthorization(SessionAuthorization.Outcome.ALLOWED, subject.account(),
                    workspace.orElseThrow().id(), workspace.orElseThrow().name().value(), decision.reason());
            case UNAUTHENTICATED -> new SessionAuthorization(SessionAuthorization.Outcome.UNAUTHENTICATED, null, null,
                    null, decision.reason());
            case FORBIDDEN -> new SessionAuthorization(SessionAuthorization.Outcome.FORBIDDEN, null, null, null,
                    decision.reason());
        };
    }

    /** {@code authorizeOperation}: may the holder of this session call an entry point declaring this requirement. */
    @Transactional(readOnly = true)
    public OperationAuthorization authorizeOperation(String sessionToken, Requirement requirement) {
        Subject subject = sessions.resolve(sessionToken);
        Decision decision = accessDecision.decide(subject, requirement, Optional.empty());
        return switch (decision.outcome()) {
            case ALLOWED -> new OperationAuthorization(OperationAuthorization.Outcome.ALLOWED, subject.account(),
                    subject.countsAsManager());
            case UNAUTHENTICATED -> new OperationAuthorization(OperationAuthorization.Outcome.UNAUTHENTICATED, null,
                    false);
            case FORBIDDEN -> new OperationAuthorization(OperationAuthorization.Outcome.FORBIDDEN, null, false);
        };
    }
}
