package com.opik.enterprise.workspace.domain.workspace;

/** Adding members was asked for without naming anyone. */
public class NoOneToAddException extends RuntimeException {

    NoOneToAddException() {
        super("Pick at least one person to add");
    }
}
