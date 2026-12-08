package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.AccessDecision;
import com.opik.enterprise.workspace.domain.Subject;
import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.pl.MyPermissions;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import com.opik.enterprise.workspace.south.port.SessionResolver;
import com.opik.enterprise.workspace.south.port.WorkspaceRepository;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** {@code getMyPermissions}: the role and permission names the holder of a session has in one workspace. */
@Service
public class MyPermissionsAppService {

    /** Refused because nobody is signed in, refused because there is no access, or granted with what they hold. */
    public record Answer(Outcome outcome, MyPermissions permissions) {

        public enum Outcome { GRANTED, UNAUTHENTICATED, FORBIDDEN }

        static Answer granted(MyPermissions permissions) {
            return new Answer(Outcome.GRANTED, permissions);
        }

        static Answer refused(Outcome outcome) {
            return new Answer(outcome, null);
        }
    }

    private final SessionResolver sessions;
    private final WorkspaceRepository workspaces;
    private final AccessDecision accessDecision;

    MyPermissionsAppService(SessionResolver sessions, WorkspaceRepository workspaces, RoleRepository roles) {
        this.sessions = sessions;
        this.workspaces = workspaces;
        this.accessDecision = new AccessDecision(roles);
    }

    /** Decided by {@link AccessDecision}: a non-member, a missing or an archived workspace are all refused alike. */
    @Transactional(readOnly = true)
    public Answer getMyPermissions(String sessionToken, String workspaceName) {
        Subject subject = sessions.resolve(sessionToken);
        if (!subject.isAuthenticated()) {
            return Answer.refused(Answer.Outcome.UNAUTHENTICATED);
        }
        return Optional.ofNullable(workspaceName)
                .flatMap(workspaces::findByName)
                .flatMap(workspace -> accessDecision.roleOf(subject, workspace))
                .map(role -> Answer.granted(of(role)))
                .orElseGet(() -> Answer.refused(Answer.Outcome.FORBIDDEN));
    }

    /** What acting with this role means: its id, name, a custom role's description and the names it grants. */
    static MyPermissions of(Role role) {
        return new MyPermissions(role.id(), role.name(), role.kind() == Role.Kind.CUSTOM ? role.description() : null,
                role.permissions().permissions().stream().map(Permission::permissionName).sorted().toList());
    }
}
