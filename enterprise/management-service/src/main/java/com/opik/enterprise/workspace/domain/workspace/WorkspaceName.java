package com.opik.enterprise.workspace.domain.workspace;

import java.util.Objects;

/** A workspace name: unique across the platform and never renamed. Format checks arrive with US-WS-01. */
public record WorkspaceName(String value) {

    public WorkspaceName {
        Objects.requireNonNull(value, "workspace name");
    }

    public static WorkspaceName of(String value) {
        return new WorkspaceName(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
