package com.opik.enterprise.workspace.domain.serviceaccount;

/** A key just revoked: the service account without it, and the key that is gone. */
public record RevokedKey(ServiceAccount serviceAccount, ApiKey key) {
}
