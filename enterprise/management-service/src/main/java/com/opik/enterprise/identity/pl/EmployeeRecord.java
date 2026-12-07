package com.opik.enterprise.identity.pl;

/**
 * What identity knows about one employee for other contexts: name and department, and whether they have ever signed
 * in (are a user). Name and department are null when nothing is known about the account.
 */
public record EmployeeRecord(String account, String name, String department, boolean everSignedIn) {
}
