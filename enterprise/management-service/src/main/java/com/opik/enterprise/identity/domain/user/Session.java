package com.opik.enterprise.identity.domain.user;

import java.time.Instant;

/** One signed-in browser. The id is a digest of the cookie token, never the token itself. */
public record Session(String id, Instant expiresAt) {

    public boolean isAlive(Instant now) {
        return now.isBefore(expiresAt);
    }
}
