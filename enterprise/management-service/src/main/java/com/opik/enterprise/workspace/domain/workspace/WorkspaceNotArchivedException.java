package com.opik.enterprise.workspace.domain.workspace;

/** Only an archived workspace can be restored. */
public class WorkspaceNotArchivedException extends RuntimeException {

    WorkspaceNotArchivedException(String name) {
        super("The workspace is not archived: " + name);
    }
}
