package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.AccessDecision;
import com.opik.enterprise.workspace.domain.Requirement;
import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.domain.workspace.Membership;
import com.opik.enterprise.workspace.pl.MyPermissions;
import com.opik.enterprise.workspace.pl.WorkspaceMember;
import com.opik.enterprise.workspace.south.port.MemberProfiles;
import com.opik.enterprise.workspace.south.port.MemberProfiles.MemberProfile;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** {@code listMembers} and {@code getMyPermissions} (US-MEM-01): who can reach a workspace, and what I may do there. */
@Service
public class WorkspaceMembersAppService {

    private static final Requirement MANAGE_MEMBERS = Requirement.permissions(Set.of(Permission.MEMBER_MANAGE));

    private final WorkspaceGate gate;
    private final RoleRepository roles;
    private final MemberProfiles profiles;
    private final AccessDecision accessDecision;

    WorkspaceMembersAppService(WorkspaceGate gate, RoleRepository roles, MemberProfiles profiles) {
        this.gate = gate;
        this.roles = roles;
        this.profiles = profiles;
        this.accessDecision = new AccessDecision(roles);
    }

    /** The members of the workspace, in the order they joined; only for whoever holds {@code member_manage} there. */
    @Transactional(readOnly = true)
    public Guarded<List<WorkspaceMember>> listMembers(String sessionToken, String workspaceName) {
        return gate.inWorkspace(sessionToken, workspaceName, MANAGE_MEMBERS, (subject, workspace) -> {
            Map<String, MemberProfile> known = profiles.of(
                    workspace.members().stream().map(Membership::account).toList());
            return workspace.members().stream()
                    .map(membership -> toMember(membership, known.get(membership.account())))
                    .toList();
        });
    }

    /** The role I act with in the workspace and its permission names; for anyone who can enter it. */
    @Transactional(readOnly = true)
    public Guarded<MyPermissions> getMyPermissions(String sessionToken, String workspaceName) {
        return gate.inWorkspace(sessionToken, workspaceName, Requirement.member(), (subject, workspace) -> {
            Role role = accessDecision.roleOf(subject, workspace).orElseThrow();
            return new MyPermissions(role.id(), role.name(), role.permissions().permissions().stream()
                    .sorted(Comparator.naturalOrder())
                    .map(Permission::permissionName)
                    .toList());
        });
    }

    private WorkspaceMember toMember(Membership membership, MemberProfile profile) {
        String roleName = roles.findById(membership.roleId()).map(Role::name).orElse(membership.roleId());
        return new WorkspaceMember(membership.account(), profile.name(), profile.department(), membership.roleId(),
                roleName, membership.joinedAt(), profile.neverSignedIn());
    }
}
