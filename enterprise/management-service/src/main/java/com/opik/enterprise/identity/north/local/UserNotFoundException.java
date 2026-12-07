package com.opik.enterprise.identity.north.local;

/** No one with this account ever signed in. */
public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException(String account) {
        super("No user " + account);
    }
}
