package com.opik.enterprise.workspace.domain.serviceaccount;

/** The service account has no key with this id (never had, or it was already deleted); nothing was changed. */
public class ApiKeyNotFoundException extends RuntimeException {

    public ApiKeyNotFoundException(String keyId) {
        super("No such key of this service account: " + keyId);
    }
}
