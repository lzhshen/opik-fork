package com.opik.enterprise.workspace.domain;

import com.opik.enterprise.workspace.domain.role.PermissionSet;
import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import java.util.Optional;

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
        Optional<PermissionSet> granted = workspace.flatMap(target -> permissionsOf(subject, target));
        if (granted.isEmpty()) {
            return Decision.forbidden("Not a member of this workspace");
        }
        Requirement.Permissions needed = (Requirement.Permissions) requirement;
        return granted.get().covers(needed.permissions())
                ? Decision.allowed()
                : Decision.forbidden("Missing permission");
    }

    /** What this subject may do in this workspace; empty when they have no access to it at all. */
    public Optional<PermissionSet> permissionsOf(Subject subject, Workspace workspace) {
        return workspace.roleOf(subject.account())
                .flatMap(roles::findById)
                .map(Role::permissions);
    }
}
