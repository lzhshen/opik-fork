package com.opik.enterprise.identity.south.port;

/** Checks the built-in admin account's password; independent of the identity source (rule 5, Q5). */
public interface BuiltInAdminAuthenticator {

    String ACCOUNT = "admin";

    /** Whether the deployment has the built-in admin account switched on. */
    boolean enabled();

    /** True only when the account is enabled and both username and password match. */
    boolean verify(String username, String password);
}
