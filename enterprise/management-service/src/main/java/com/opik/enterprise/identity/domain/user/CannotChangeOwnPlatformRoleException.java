package com.opik.enterprise.identity.domain.user;

/** A platform admin tried to change their own platform role; another admin must do it (rule 1). */
public class CannotChangeOwnPlatformRoleException extends IllegalStateException {

    public CannotChangeOwnPlatformRoleException(String account) {
        super("User " + account + " cannot change their own platform role");
    }
}
