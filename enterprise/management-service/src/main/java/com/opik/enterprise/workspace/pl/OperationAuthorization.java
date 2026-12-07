package com.opik.enterprise.workspace.pl;

/** The answer to "may the holder of this session call this management-service entry point"; who, when allowed. */
public record OperationAuthorization(Outcome outcome, String account, boolean platformAdmin) {

    public enum Outcome {
        ALLOWED, UNAUTHENTICATED, FORBIDDEN
    }
}
