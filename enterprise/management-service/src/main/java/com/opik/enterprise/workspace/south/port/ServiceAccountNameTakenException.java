package com.opik.enterprise.workspace.south.port;

/** Another service account in the same workspace already has this name (Q6); other workspaces may reuse it. */
public class ServiceAccountNameTakenException extends RuntimeException {

    public ServiceAccountNameTakenException(String name, Throwable cause) {
        super("A service account with this name already exists in the workspace: " + name, cause);
    }
}
