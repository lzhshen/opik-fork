package com.opik.enterprise.identity.domain.user;

/** A disabled or deactivated user tried to sign in (rule 5). */
public class UserDisabledException extends IllegalStateException {

    public UserDisabledException(String account) {
        super("User " + account + " is disabled");
    }
}
