package com.opik.enterprise.identity.domain.user;

/** A disabled user tried to sign in (rule 5). */
public class UserDisabledException extends RuntimeException {

    public UserDisabledException(String account) {
        super("User " + account + " is disabled");
    }
}
