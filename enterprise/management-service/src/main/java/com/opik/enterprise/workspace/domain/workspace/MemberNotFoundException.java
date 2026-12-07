package com.opik.enterprise.workspace.domain.workspace;

/** The person is not a member of this workspace, so there is no role to change and nobody to remove. */
public class MemberNotFoundException extends RuntimeException {

    MemberNotFoundException(String account) {
        super("Not a member of this workspace: " + account);
    }
}
