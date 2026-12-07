package com.opik.enterprise.workspace.pl;

/**
 * The answer to one of Opik's callbacks, "may the holder of this session or key make this request in this workspace".
 * When allowed it carries who is acting and in which workspace, which is what Opik records as the operator and the
 * data's workspace.
 */
public record CallbackAuthorization(Outcome outcome, String account, String workspaceId, String workspaceName,
        String reason) {

    public enum Outcome {
        ALLOWED, UNAUTHENTICATED, FORBIDDEN
    }
}
