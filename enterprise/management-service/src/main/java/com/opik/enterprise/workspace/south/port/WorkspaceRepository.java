package com.opik.enterprise.workspace.south.port;

import com.opik.enterprise.workspace.domain.workspace.Workspace;
import java.util.Optional;

/** Where workspaces and their memberships are kept. */
public interface WorkspaceRepository {

    Optional<Workspace> findByName(String name);
}
