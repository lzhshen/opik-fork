package com.opik.enterprise.workspace.north.local;

/** The answer to a request made in a workspace: the result when allowed, or why it was refused (401 or 403). */
public record Guarded<T>(Outcome outcome, T value) {

    public enum Outcome {
        ALLOWED, UNAUTHENTICATED, FORBIDDEN
    }

    static <T> Guarded<T> allowed(T value) {
        return new Guarded<>(Outcome.ALLOWED, value);
    }

    static <T> Guarded<T> refused(Outcome outcome) {
        return new Guarded<>(outcome, null);
    }
}
