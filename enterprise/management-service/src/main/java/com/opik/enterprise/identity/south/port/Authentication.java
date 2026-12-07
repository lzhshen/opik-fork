package com.opik.enterprise.identity.south.port;

/** Outcome of one sign-in attempt at the identity source (CAP-IDP). */
public sealed interface Authentication {

    record Authenticated(EmployeeProfile profile) implements Authentication {
    }

    /** The source refused or did not answer in time. {@code account} is known only when the source reported it. */
    record Failed(SignInFailure reason, String account) implements Authentication {
    }
}
