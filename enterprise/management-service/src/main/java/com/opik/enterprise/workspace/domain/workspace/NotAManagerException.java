package com.opik.enterprise.workspace.domain.workspace;

/** The person does not manage this workspace (not a member, or a member with another role): nothing to revoke. */
public class NotAManagerException extends RuntimeException {

    NotAManagerException(String account) {
        super("Not a manager of this workspace: " + account);
    }
}
