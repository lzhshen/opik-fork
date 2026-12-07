package com.opik.enterprise.identity.north.local;

import com.opik.enterprise.identity.domain.user.Principal;

/** Outcome of a sign-in: a fresh session token for the cookie, or why there is none. */
public sealed interface SignInResult {

    record SignedIn(String sessionToken, Principal principal) implements SignInResult {
    }

    /** {@code reason} names the failure for the login page; never contains credentials. */
    record Refused(String reason) implements SignInResult {
    }
}
