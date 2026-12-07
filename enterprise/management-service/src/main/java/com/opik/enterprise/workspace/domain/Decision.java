package com.opik.enterprise.workspace.domain;

/** The answer to one request: allowed, not authenticated (401) or forbidden (403), with the reason. */
public record Decision(Outcome outcome, String reason) {

    public enum Outcome {
        ALLOWED, UNAUTHENTICATED, FORBIDDEN
    }

    static Decision allowed() {
        return new Decision(Outcome.ALLOWED, "allowed");
    }

    static Decision unauthenticated() {
        return new Decision(Outcome.UNAUTHENTICATED, "Not authenticated");
    }

    static Decision forbidden(String reason) {
        return new Decision(Outcome.FORBIDDEN, reason);
    }

    public boolean isAllowed() {
        return outcome == Outcome.ALLOWED;
    }
}
