package com.opik.enterprise.identity.south.port;

/** What the identity source or the employee directory knows about a person. */
public record EmployeeProfile(String account, String name, String department) {
}
