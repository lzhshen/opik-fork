package com.opik.enterprise.workspace.domain.workspace;

/** Archiving this workspace would leave none in use; at least one must stay unarchived (rule 2). */
public class LastActiveWorkspaceException extends RuntimeException {

    LastActiveWorkspaceException(String name) {
        super("At least one workspace must stay unarchived: " + name);
    }
}
