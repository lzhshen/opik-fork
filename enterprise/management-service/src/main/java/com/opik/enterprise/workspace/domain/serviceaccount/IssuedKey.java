package com.opik.enterprise.workspace.domain.serviceaccount;

/**
 * A key just issued: the service account now holding it, the key as kept, and its full secret, which is handed out
 * this once and is never kept nor printed.
 */
public record IssuedKey(ServiceAccount serviceAccount, ApiKey key, String secret) {

    @Override
    public String toString() {
        return "IssuedKey[serviceAccount=" + serviceAccount.id() + ", key=" + key + ", secret=***]";
    }
}
