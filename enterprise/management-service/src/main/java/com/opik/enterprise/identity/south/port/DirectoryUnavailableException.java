package com.opik.enterprise.identity.south.port;

/** The employee directory could not be reached; callers must report it rather than show "nobody found". */
public class DirectoryUnavailableException extends RuntimeException {

    public DirectoryUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
