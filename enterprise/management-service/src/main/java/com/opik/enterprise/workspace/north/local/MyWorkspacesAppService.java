package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.Subject;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceName;
import com.opik.enterprise.workspace.pl.MyWorkspace;
import com.opik.enterprise.workspace.south.port.SessionResolver;
import com.opik.enterprise.workspace.south.port.WorkspaceRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** {@code listMyWorkspaces}: the workspaces the holder of a session can enter. */
@Service
public class MyWorkspacesAppService {

    private final SessionResolver sessions;
    private final WorkspaceRepository workspaces;

    MyWorkspacesAppService(SessionResolver sessions, WorkspaceRepository workspaces) {
        this.sessions = sessions;
        this.workspaces = workspaces;
    }

    /**
     * Oldest first, archived ones left out (rule 2). A platform admin can enter every unarchived workspace without
     * being a member (rule 1); anyone else only those they belong to. Empty when the session does not count.
     */
    @Transactional(readOnly = true)
    public Optional<List<MyWorkspace>> listMyWorkspaces(String sessionToken) {
        Subject subject = sessions.resolve(sessionToken);
        if (!subject.isAuthenticated()) {
            return Optional.empty();
        }
        List<WorkspaceName> names = subject.countsAsManager()
                ? workspaces.findUsableNames()
                : workspaces.findUsableNamesWithMember(subject.account());
        return Optional.of(names.stream().map(name -> new MyWorkspace(name.value())).toList());
    }
}
