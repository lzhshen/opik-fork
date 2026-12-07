package com.opik.enterprise.workspace.north.local;

/** No workspace has the name asked for. */
public class WorkspaceNotFoundException extends RuntimeException {

    WorkspaceNotFoundException(String name) {
        super("No workspace is named " + name);
    }
}
