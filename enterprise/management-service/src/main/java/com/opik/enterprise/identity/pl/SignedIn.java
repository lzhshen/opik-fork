package com.opik.enterprise.identity.pl;

import java.time.Instant;

/** Someone signed in; audit subscribes (design §3.3, events). */
public record SignedIn(String account, String name, boolean builtInAdmin, Instant at) {
}
