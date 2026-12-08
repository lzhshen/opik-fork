package com.opik.enterprise.workspace.domain.role;

/** Members still hold this custom role in some workspace; reassign them before deleting it (rules.md §6). */
public class RoleInUseException extends RuntimeException {

    private final long membersUsing;

    public RoleInUseException(long membersUsing, Throwable cause) {
        super(membersUsing + " member(s) use this role", cause);
        this.membersUsing = membersUsing;
    }

    public long membersUsing() {
        return membersUsing;
    }
}
