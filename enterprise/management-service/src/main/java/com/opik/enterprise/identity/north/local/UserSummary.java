package com.opik.enterprise.identity.north.local;

import java.time.Instant;

/**
 * One row of the admin console's user list: an employee who signed in at least once. {@code lastSignInAt} is null
 * when the sign-in predates it being recorded.
 */
public record UserSummary(String account, String name, String department, String platformRole, String status,
        Instant lastSignInAt) {
}
