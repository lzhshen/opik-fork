package com.opik.enterprise.workspace.domain;

import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.domain.role.PermissionSet;
import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccount;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import java.util.Optional;
import java.util.Set;

/**
 * The one place that answers "may this subject do this here" (rules.md §1). Every Opik callback is decided here, so
 * pages and APIs never disagree.
 */
public final class AccessDecision {

    private final RoleRepository roles;

    public AccessDecision(RoleRepository roles) {
        this.roles = roles;
    }

    public Decision decide(Subject subject, Requirement requirement, Optional<Workspace> workspace) {
        if (!subject.isAuthenticated()) {
            return Decision.unauthenticated();
        }
        if (requirement instanceof Requirement.Unrecognized) {
            return Decision.forbidden("Unrecognised request");
        }
        if (requirement instanceof Requirement.PlatformAdmin) {
            return subject.countsAsManager() ? Decision.allowed() : Decision.forbidden("Platform admins only");
        }
        if (requirement instanceof Requirement.WorkspaceManager) {
            return managesWorkspace(subject, workspace)
                    ? Decision.allowed()
                    : Decision.forbidden("Only managers of this workspace");
        }
        Optional<PermissionSet> granted = workspace.flatMap(target -> permissionsOf(subject, target));
        if (granted.isEmpty()) {
            return Decision.forbidden("No access to this workspace");
        }
        if (requirement instanceof Requirement.Member) {
            return Decision.allowed();
        }
        Requirement.Permissions needed = (Requirement.Permissions) requirement;
        return granted.get().covers(needed.permissions())
                ? Decision.allowed()
                : Decision.forbidden("Missing permission");
    }

    /** A platform admin manages every existing workspace, archived or not; others need to manage its members. */
    private boolean managesWorkspace(Subject subject, Optional<Workspace> workspace) {
        if (subject.countsAsManager()) {
            return workspace.isPresent();
        }
        return workspace.flatMap(target -> permissionsOf(subject, target))
                .filter(granted -> granted.covers(Set.of(Permission.MEMBER_MANAGE)))
                .isPresent();
    }

    /**
     * What this subject may do in this workspace; empty when they have no access to it at all.
     */
    public Optional<PermissionSet> permissionsOf(Subject subject, Workspace workspace) {
        return roleOf(subject, workspace).map(Role::permissions);
    }

    /**
     * The role this subject acts with in this workspace; empty when they have no access to it at all. A platform
     * admin borrows Manage in every unarchived workspace without being a member; a service account's key holds its
     * Read or Write role in its own workspace only; an archived workspace is closed to everyone.
     */
    public Optional<Role> roleOf(Subject subject, Workspace workspace) {
        if (!subject.isAuthenticated() || !workspace.isUsable()) {
            return Optional.empty();
        }
        if (subject.countsAsManager()) {
            return roles.findById(Role.MANAGE_ID);
        }
        if (subject.serviceAccount().isPresent()) {
            ServiceAccount holder = subject.serviceAccount().get();
            return holder.workspaceId().equals(workspace.id())
                    ? roles.findById(holder.role().roleId())
                    : Optional.empty();
        }
        return workspace.roleOf(subject.account()).flatMap(roles::findById);
    }
}
