package com.opik.enterprise.identity.domain.user;

/** The built-in admin account's platform role cannot be changed (rule 5). */
public class BuiltInAdminImmutableException extends IllegalStateException {

    public BuiltInAdminImmutableException(String account) {
        super("The built-in admin account " + account + " cannot be changed");
    }
}
