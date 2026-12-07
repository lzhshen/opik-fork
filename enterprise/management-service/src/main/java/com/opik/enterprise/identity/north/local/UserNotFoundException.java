package com.opik.enterprise.identity.north.local;

/** Nobody has signed in under this account, so there is no user to change. */
public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException(String account) {
        super("No user " + account);
    }
}
