package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.AccessDecision;
import com.opik.enterprise.workspace.domain.Decision;
import com.opik.enterprise.workspace.domain.Requirement;
import com.opik.enterprise.workspace.domain.Subject;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import com.opik.enterprise.workspace.south.port.SessionResolver;
import com.opik.enterprise.workspace.south.port.WorkspaceRepository;
import java.util.Optional;
import java.util.function.BiFunction;
import org.springframework.stereotype.Component;

/**
 * The way into a workspace for the page's own endpoints: resolves the session, asks the access decision and only then
 * lets the use case run; otherwise answers why not (401 or 403) without touching anything.
 */
@Component
class WorkspaceGate {

    private final SessionResolver sessions;
    private final WorkspaceRepository workspaces;
    private final AccessDecision accessDecision;

    WorkspaceGate(SessionResolver sessions, WorkspaceRepository workspaces, RoleRepository roles) {
        this.sessions = sessions;
        this.workspaces = workspaces;
        this.accessDecision = new AccessDecision(roles);
    }

    <T> Guarded<T> inWorkspace(String sessionToken, String workspaceName, Requirement requirement,
            BiFunction<Subject, Workspace, T> answer) {
        Subject subject = sessions.resolve(sessionToken);
        Optional<Workspace> workspace = subject.isAuthenticated()
                ? workspaces.findByName(workspaceName)
                : Optional.empty();
        Decision decision = accessDecision.decide(subject, requirement, workspace);
        return switch (decision.outcome()) {
            case ALLOWED -> Guarded.allowed(answer.apply(subject, workspace.orElseThrow()));
            case UNAUTHENTICATED -> Guarded.refused(Guarded.Outcome.UNAUTHENTICATED);
            case FORBIDDEN -> Guarded.refused(Guarded.Outcome.FORBIDDEN);
        };
    }
}
