package com.opik.enterprise.workspace.pl;

/**
 * The answer to "may this session make this request in this workspace". When allowed it carries who is acting and in
 * which workspace, which is what Opik records as the operator and the data's workspace.
 */
public record SessionAuthorization(Outcome outcome, String account, String workspaceId, String workspaceName,
        String reason) {

    public enum Outcome {
        ALLOWED, UNAUTHENTICATED, FORBIDDEN
    }
}
