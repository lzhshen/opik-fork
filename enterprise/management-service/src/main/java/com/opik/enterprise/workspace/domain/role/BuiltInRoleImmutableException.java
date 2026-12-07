package com.opik.enterprise.workspace.domain.role;

/** The four built-in roles cannot be changed or deleted (rules.md §1). */
public class BuiltInRoleImmutableException extends RuntimeException {

    public BuiltInRoleImmutableException(String roleId) {
        super("Built-in role cannot be changed or deleted: " + roleId);
    }
}
