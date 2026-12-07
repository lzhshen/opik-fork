package com.opik.enterprise.workspace.south.port;

/** The employee directory cannot be reached, so who an account is cannot be told right now. */
public class PeopleUnavailableException extends RuntimeException {

    public PeopleUnavailableException(Throwable cause) {
        super("The employee directory is temporarily unavailable", cause);
    }
}
