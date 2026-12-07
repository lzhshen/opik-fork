package com.opik.enterprise.workspace.domain.workspace;

/** The name breaks the naming rule: at least 3 lowercase letters, numbers or dashes, starting with a letter or number. */
public class InvalidWorkspaceNameException extends RuntimeException {

    InvalidWorkspaceNameException(String name) {
        super("Use at least 3 lowercase letters, numbers or dashes: " + name);
    }
}
