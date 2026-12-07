package com.opik.enterprise.identity.north.local;

import com.opik.enterprise.identity.domain.user.Principal;

/** Outcome of a sign-in: a fresh session token for the cookie, or why there is none. */
public sealed interface SignInResult {

    record SignedIn(String sessionToken, Principal principal) implements SignInResult {
    }

    record Refused(Reason reason) implements SignInResult {
    }

    enum Reason {
        /** The identity source refused the employee. */
        REJECTED,
        /** The identity source did not answer in time. */
        TIMED_OUT,
        /** The user is disabled. */
        DISABLED,
        /** Wrong built-in admin username or password. */
        BAD_CREDENTIALS,
        /** The deployment has switched the built-in admin account off. */
        BUILT_IN_ADMIN_DISABLED
    }
}
