package com.opik.enterprise.identity.domain.user;

import java.time.Instant;

/**
 * A signed-in session. Its id is the SHA-256 digest of the token held in the browser's {@code sessionToken} cookie;
 * the token itself is never stored.
 */
public record Session(String id, Instant expiresAt) {

    public boolean isAlive(Instant now) {
        return now.isBefore(expiresAt);
    }
}
