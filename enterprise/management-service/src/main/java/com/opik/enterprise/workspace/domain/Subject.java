package com.opik.enterprise.workspace.domain;

import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccount;
import java.util.Objects;
import java.util.Optional;

/**
 * Who is asking: nobody (no valid session or key), an employee, a platform admin, or the key of a service account in
 * effect (bound to its one workspace and its Read or Write role, rules.md §4).
 */
public final class Subject {

    private static final Subject UNAUTHENTICATED = new Subject(null, null, false, null);

    private final String account;
    private final String name;
    private final boolean platformAdmin;
    private final ServiceAccount serviceAccount;

    private Subject(String account, String name, boolean platformAdmin, ServiceAccount serviceAccount) {
        this.account = account;
        this.name = name;
        this.platformAdmin = platformAdmin;
        this.serviceAccount = serviceAccount;
    }

    public static Subject unauthenticated() {
        return UNAUTHENTICATED;
    }

    /** An employee nobody knows the name of goes by the account. */
    public static Subject employee(String account) {
        return employee(account, account);
    }

    public static Subject employee(String account, String name) {
        return new Subject(Objects.requireNonNull(account), nameOr(name, account), false, null);
    }

    public static Subject platformAdmin(String account) {
        return platformAdmin(account, account);
    }

    public static Subject platformAdmin(String account, String name) {
        return new Subject(Objects.requireNonNull(account), nameOr(name, account), true, null);
    }

    /** The holder of a key: it acts under the service account's name, which Opik records as the operator. */
    public static Subject serviceAccount(ServiceAccount holder) {
        return new Subject(holder.name(), holder.name(), false, holder);
    }

    private static String nameOr(String name, String account) {
        return name == null || name.isBlank() ? account : name;
    }

    public boolean isAuthenticated() {
        return account != null;
    }

    /** The account; only meaningful when authenticated. */
    public String account() {
        return account;
    }

    /** The person's name, or the service account's; only meaningful when authenticated. */
    public String name() {
        return name;
    }

    /** Whether this is the key of a service account rather than a person, who has an account of their own. */
    public boolean isServiceAccount() {
        return serviceAccount != null;
    }

    /** A platform admin counts as Manage in every unarchived workspace without being a member of it. */
    public boolean countsAsManager() {
        return platformAdmin;
    }

    /** The service account whose key this is; empty for people. */
    Optional<ServiceAccount> serviceAccount() {
        return Optional.ofNullable(serviceAccount);
    }
}
