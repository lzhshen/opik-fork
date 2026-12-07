package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/** A key just issued, answered this once with its full {@code secret}; it can never be fetched again. */
public record IssuedApiKey(String id, String prefix, String secret, Instant createdAt) {

    @Override
    public String toString() {
        return "IssuedApiKey[id=" + id + ", prefix=" + prefix + ", secret=***, createdAt=" + createdAt + "]";
    }
}
