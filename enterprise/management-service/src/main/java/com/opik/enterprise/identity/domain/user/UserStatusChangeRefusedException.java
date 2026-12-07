package com.opik.enterprise.identity.domain.user;

/** A platform admin's deactivation or reactivation that rule 5 does not allow; nothing was changed. */
public class UserStatusChangeRefusedException extends IllegalStateException {

    /** Why it was refused. */
    public enum Reason {
        /** Nobody deactivates themselves. */
        SELF,
        /** At least one active employee platform admin must remain; the built-in admin does not count. */
        LAST_PLATFORM_ADMIN,
        /** The built-in admin account is neither listed nor changed. */
        BUILT_IN
    }

    private final Reason reason;

    public UserStatusChangeRefusedException(String account, Reason reason) {
        super("Status of " + account + " cannot change: " + reason);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
