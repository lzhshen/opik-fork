package com.opik.enterprise.workspace.domain.role;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

/** The permission names a role grants. */
public final class PermissionSet {

    private final Set<Permission> permissions;

    private PermissionSet(Set<Permission> permissions) {
        this.permissions = permissions;
    }

    public static PermissionSet of(Collection<Permission> permissions) {
        return new PermissionSet(permissions.isEmpty()
                ? EnumSet.noneOf(Permission.class)
                : EnumSet.copyOf(permissions));
    }

    /**
     * This set with {@code added} granted and {@code removed} taken away (rules.md §6: a custom role is its base role
     * plus or minus individual names). The set itself is left as it is.
     */
    public PermissionSet adjust(Collection<Permission> added, Collection<Permission> removed) {
        Set<Permission> adjusted = EnumSet.noneOf(Permission.class);
        adjusted.addAll(permissions);
        adjusted.addAll(added);
        adjusted.removeAll(removed);
        return new PermissionSet(adjusted);
    }

    public boolean contains(Permission permission) {
        return permissions.contains(permission);
    }

    /** Enough for the request: every required name is granted (several names on one endpoint must all be held). */
    public boolean covers(Collection<Permission> required) {
        return permissions.containsAll(required);
    }

    public Set<Permission> permissions() {
        return Set.copyOf(permissions);
    }

    public int size() {
        return permissions.size();
    }
}
