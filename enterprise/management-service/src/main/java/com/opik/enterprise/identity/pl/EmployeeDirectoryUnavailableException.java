package com.opik.enterprise.identity.pl;

/** The employee directory could not be reached, so who these accounts are cannot be answered right now. */
public class EmployeeDirectoryUnavailableException extends RuntimeException {

    public EmployeeDirectoryUnavailableException(Throwable cause) {
        super("The employee directory is temporarily unavailable", cause);
    }
}
