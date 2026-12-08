package com.opik.enterprise.identity.pl;

import java.time.Instant;

/** Someone signed out and their session was ended; audit subscribes (design §3.3, rule 7). */
public record SignedOut(String account, String name, Instant at) {
}
