package com.opik.enterprise.workspace.domain.workspace;

/** The person already manages this workspace, so there is nothing to appoint. */
public class AlreadyManagerException extends RuntimeException {

    AlreadyManagerException(String account) {
        super("Already a manager of this workspace: " + account);
    }
}
