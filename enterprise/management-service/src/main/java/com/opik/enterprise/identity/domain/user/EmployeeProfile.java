package com.opik.enterprise.identity.domain.user;

import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;

/** What the identity source vouched for at sign-in. */
public record EmployeeProfile(String account, String displayName, String department) {

    public EmployeeProfile {
        Objects.requireNonNull(account, "account");
    }

    /** Whether the name, account or department contains the keyword, ignoring case; a blank keyword matches all. */
    public boolean matches(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        String wanted = keyword.strip().toLowerCase(Locale.ROOT);
        return Stream.of(displayName, account, department)
                .filter(Objects::nonNull)
                .anyMatch(field -> field.toLowerCase(Locale.ROOT).contains(wanted));
    }
}
