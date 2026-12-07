package com.opik.enterprise.workspace.domain.role;

/** No role has this id. */
public class UnknownRoleException extends RuntimeException {

    public UnknownRoleException(String roleId) {
        super("No such role: " + roleId);
    }
}
