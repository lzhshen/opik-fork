package com.opik.enterprise.workspace.domain;

import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccount;
import java.util.Objects;
import java.util.Optional;

/**
 * Who is asking: nobody (no valid session or key), an employee, a platform admin, or the key of a service account in
 * effect (bound to its one workspace and its Read or Write role, rules.md §4).
 */
public final class Subject {

    private static final Subject UNAUTHENTICATED = new Subject(null, false, null);

    private final String account;
    private final boolean platformAdmin;
    private final ServiceAccount serviceAccount;

    private Subject(String account, boolean platformAdmin, ServiceAccount serviceAccount) {
        this.account = account;
        this.platformAdmin = platformAdmin;
        this.serviceAccount = serviceAccount;
    }

    public static Subject unauthenticated() {
        return UNAUTHENTICATED;
    }

    public static Subject employee(String account) {
        return new Subject(Objects.requireNonNull(account), false, null);
    }

    public static Subject platformAdmin(String account) {
        return new Subject(Objects.requireNonNull(account), true, null);
    }

    /** The holder of a key: it acts under the service account's name, which Opik records as the operator. */
    public static Subject serviceAccount(ServiceAccount holder) {
        return new Subject(holder.name(), false, holder);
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

    /** The service account whose key this is; empty for people. */
    Optional<ServiceAccount> serviceAccount() {
        return Optional.ofNullable(serviceAccount);
    }
}
