package com.opik.enterprise.workspace.domain;

import java.util.Objects;

/** Who is asking: nobody (no valid session), an employee, or a platform admin. */
public final class Subject {

    private static final Subject UNAUTHENTICATED = new Subject(null, false);

    private final String account;
    private final boolean platformAdmin;

    private Subject(String account, boolean platformAdmin) {
        this.account = account;
        this.platformAdmin = platformAdmin;
    }

    public static Subject unauthenticated() {
        return UNAUTHENTICATED;
    }

    public static Subject employee(String account) {
        return new Subject(Objects.requireNonNull(account), false);
    }

    public static Subject platformAdmin(String account) {
        return new Subject(Objects.requireNonNull(account), true);
    }

    public boolean isAuthenticated() {
        return account != null;
    }

    /** The account; only meaningful when authenticated. */
    public String account() {
        return account;
    }

    /** A platform admin counts as Manage in every unarchived workspace without being a member of it. */
    public boolean countsAsManager() {
        return platformAdmin;
    }
}
