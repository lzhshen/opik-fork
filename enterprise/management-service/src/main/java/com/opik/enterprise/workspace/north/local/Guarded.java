package com.opik.enterprise.workspace.north.local;

import java.util.function.Function;

/** The answer to a request made in a workspace: the result when allowed, or why it was refused (401 or 403). */
public record Guarded<T>(Outcome outcome, T value) {

    public enum Outcome {
        ALLOWED, UNAUTHENTICATED, FORBIDDEN
    }

    /** The same answer, its result (when allowed) turned into another shape. */
    public <R> Guarded<R> map(Function<T, R> mapping) {
        return outcome == Outcome.ALLOWED ? allowed(mapping.apply(value)) : refused(outcome);
    }

    static <T> Guarded<T> allowed(T value) {
        return new Guarded<>(Outcome.ALLOWED, value);
    }

    static <T> Guarded<T> refused(Outcome outcome) {
        return new Guarded<>(outcome, null);
    }
}
