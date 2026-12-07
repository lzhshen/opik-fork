package com.opik.enterprise.workspace.domain;

import com.opik.enterprise.workspace.domain.role.Permission;
import java.util.Set;

/** What a request needs in its workspace: some permission names, or being a member. */
public sealed interface Requirement {

    static Requirement permissions(Set<Permission> permissions) {
        return new Permissions(Set.copyOf(permissions));
    }

    static Requirement unrecognized() {
        return Unrecognized.INSTANCE;
    }

    /** Every one of these names must be held. */
    record Permissions(Set<Permission> permissions) implements Requirement {
    }

    /** The request could not be recognised (a name outside the catalog, an address outside the address table). */
    enum Unrecognized implements Requirement {
        INSTANCE
    }
}
