package com.opik.enterprise.workspace.domain.workspace;

/** The person already belongs to the workspace; a person holds one role per workspace (rule 1). */
public class MemberAlreadyInWorkspaceException extends RuntimeException {

    MemberAlreadyInWorkspaceException(String account) {
        super("Already a member of the workspace: " + account);
    }
}
