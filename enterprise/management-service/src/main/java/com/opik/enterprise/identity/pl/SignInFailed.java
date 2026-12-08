package com.opik.enterprise.identity.pl;

import java.time.Instant;

/**
 * A sign-in attempt failed. {@code account} is null when the attempt never named one; {@code reason} is one of
 * {@code REJECTED}, {@code TIMED_OUT}, {@code DISABLED}, {@code BAD_CREDENTIALS}, {@code BUILT_IN_ADMIN_DISABLED}.
 * {@code name} is the person's name as far as it is known, else the account.
 */
public record SignInFailed(String account, String name, String reason, Instant at) {
}
