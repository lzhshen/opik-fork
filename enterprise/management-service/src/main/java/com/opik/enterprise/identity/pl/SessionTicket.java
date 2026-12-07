package com.opik.enterprise.identity.pl;

import java.time.Instant;

/** A newly opened session: the token goes into the {@code sessionToken} cookie and is returned only this once. */
public record SessionTicket(String token, Instant expiresAt) {

    @Override
    public String toString() {
        return "SessionTicket[token=redacted, expiresAt=" + expiresAt + "]";
    }
}
