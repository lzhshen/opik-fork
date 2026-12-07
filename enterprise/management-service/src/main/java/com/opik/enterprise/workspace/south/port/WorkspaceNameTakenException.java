package com.opik.enterprise.workspace.south.port;

/** Another workspace, archived or not, already has this name (Q7: archived names are not reused). */
public class WorkspaceNameTakenException extends RuntimeException {

    public WorkspaceNameTakenException(String name, Throwable cause) {
        super("A workspace with this name already exists: " + name, cause);
    }
}
