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
