package com.opik.enterprise.workspace.domain.workspace;

/** The workspace is archived: nothing about its membership may change until it is restored. */
public class WorkspaceArchivedException extends RuntimeException {

    WorkspaceArchivedException(String name) {
        super("The workspace is archived: " + name);
    }
}
