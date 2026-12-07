package com.opik.enterprise.identity.domain.user;

import java.util.Objects;

/** What the identity source vouched for at sign-in. */
public record EmployeeProfile(String account, String displayName, String department) {

    public EmployeeProfile {
        Objects.requireNonNull(account, "account");
    }
}
