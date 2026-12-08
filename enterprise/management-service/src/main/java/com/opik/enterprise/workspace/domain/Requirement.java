package com.opik.enterprise.workspace.domain;

import com.opik.enterprise.workspace.domain.role.Permission;
import java.util.Set;

/**
 * What a request needs: some permission names or being a member in its workspace, or being a platform admin whatever
 * the workspace (the admin console).
 */
public sealed interface Requirement {

    static Requirement permissions(Set<Permission> permissions) {
        return new Permissions(Set.copyOf(permissions));
    }

    static Requirement member() {
        return Member.INSTANCE;
    }

    static Requirement platformAdmin() {
        return PlatformAdmin.INSTANCE;
    }

    static Requirement workspaceManager() {
        return WorkspaceManager.INSTANCE;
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

    /** Being a member of the workspace is enough (Opik's reads that declare no name). */
    enum Member implements Requirement {
        INSTANCE
    }

    /**
     * Managing the workspace: its members who may manage members while it is open, or a platform admin whatever its
     * state, archived included (a workspace's activity log, US-AUD-04).
     */
    enum WorkspaceManager implements Requirement {
        INSTANCE
    }

    /** Only a platform admin; no workspace is involved. */
    enum PlatformAdmin implements Requirement {
        INSTANCE
    }
}
