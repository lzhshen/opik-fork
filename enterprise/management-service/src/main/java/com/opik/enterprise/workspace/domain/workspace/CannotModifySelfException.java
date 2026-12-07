package com.opik.enterprise.workspace.domain.workspace;

/** A manager tried to change their own role or remove themselves (rule 3). */
public class CannotModifySelfException extends RuntimeException {

    CannotModifySelfException(String account) {
        super("You cannot change or remove yourself: " + account);
    }
}
