package com.opik.enterprise.identity.pl;

/**
 * What identity knows about one account, for another context adding or listing people ({@code lookupEmployees}):
 * whether the employee directory has them, whether they are a platform admin, and their name and department (the
 * account itself when nobody knows a name).
 */
public record LookedUpAccount(String account, boolean employee, boolean platformAdmin, String name,
        String department) {
}
