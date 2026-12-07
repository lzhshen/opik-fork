package com.opik.enterprise.workspace.domain.serviceaccount;

import java.time.Instant;
import java.util.Optional;

/**
 * One key of a service account: after it was issued only its prefix and the SHA-256 digest of its secret are known;
 * the secret itself is never kept.
 */
public record ApiKey(String id, String prefix, String secretHash, Instant createdAt, Instant lastUsedAt) {

    /** The digest a key with this secret is kept under, to find its service account without keeping the secret. */
    public static String digestOf(String secret) {
        return KeySecret.digestOf(secret);
    }

    public Optional<Instant> lastUsed() {
        return Optional.ofNullable(lastUsedAt);
    }
}
