package com.opik.enterprise.workspace.domain.workspace;

/** The workspace is archived: nothing about its members can change until it is restored (rule 2). */
public class WorkspaceArchivedException extends RuntimeException {

    WorkspaceArchivedException(String name) {
        super("The workspace is archived: " + name);
    }
}
