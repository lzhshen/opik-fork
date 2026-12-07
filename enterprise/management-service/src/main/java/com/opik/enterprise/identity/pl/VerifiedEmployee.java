package com.opik.enterprise.identity.pl;

/** An employee the identity source has just vouched for at sign-in. */
public record VerifiedEmployee(String account, String displayName, String department) {
}
