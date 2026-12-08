package com.opik.enterprise.identity.pl;

import java.time.Instant;

/** A platform admin deactivated someone, whose sessions ended with it; audit subscribes (design §3.3, rule 7). */
public record UserDeactivated(String account, String name, String operator, String operatorName, Instant at) {
}
