package com.opik.enterprise.workspace.south.port;

/** No service account with this id in this workspace. */
public class ServiceAccountNotFoundException extends RuntimeException {

    public ServiceAccountNotFoundException(String id) {
        super("No such service account in the workspace: " + id);
    }
}
