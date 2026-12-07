package com.opik.enterprise.workspace.domain.serviceaccount;

import java.time.Instant;
import java.util.Optional;

/** One key of a service account: only its prefix is known after it was issued; the secret itself is never kept. */
public record ApiKey(String id, String prefix, Instant createdAt, Instant lastUsedAt) {

    public Optional<Instant> lastUsed() {
        return Optional.ofNullable(lastUsedAt);
    }
}
