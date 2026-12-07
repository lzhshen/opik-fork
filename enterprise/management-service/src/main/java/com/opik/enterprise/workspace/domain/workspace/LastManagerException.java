package com.opik.enterprise.workspace.domain.workspace;

/** Demoting or removing this person would leave the workspace without a manager; only a platform admin may (rule 2). */
public class LastManagerException extends RuntimeException {

    LastManagerException(String account) {
        super("A workspace must keep at least one manager: " + account);
    }
}
