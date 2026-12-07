package com.opik.enterprise.identity.pl;

import java.time.Instant;

/** A platform admin reactivated someone, who may sign in again; audit subscribes (design §3.3, rule 7). */
public record UserReactivated(String account, String operator, Instant at) {
}
