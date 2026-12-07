package com.opik.enterprise.workspace.south.port;

import com.opik.enterprise.workspace.domain.workspace.WorkspaceName;

/** A workspace someone can enter, with the name of the role they hold in it (built-in or custom). */
public record UsableWorkspace(WorkspaceName name, String roleName) {
}
