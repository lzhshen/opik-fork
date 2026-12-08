package com.opik.enterprise.workspace.domain.role;

/** A custom role's name is required and fits in 64 characters (rules.md §6). */
public class InvalidRoleNameException extends RuntimeException {

    private final Reason reason;

    public InvalidRoleNameException(Reason reason) {
        super(reason == Reason.REQUIRED ? "A role name is required" : "A role name is at most 64 characters");
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }

    public enum Reason {
        REQUIRED, TOO_LONG
    }
}
