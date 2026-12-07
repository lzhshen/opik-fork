package com.opik.enterprise.identity.domain.user;

/** Demoting this person would leave no employee platform admin; the built-in admin does not count (rule 1, rule 5). */
public class LastPlatformAdminException extends IllegalStateException {

    public LastPlatformAdminException(String account) {
        super("User " + account + " is the last platform admin");
    }
}
