package com.opik.enterprise.workspace.domain.role;

/** Another role already has this name (rules.md §6). */
public class RoleNameTakenException extends RuntimeException {

    public RoleNameTakenException(String name, Throwable cause) {
        super("A role with this name already exists: " + name, cause);
    }
}
