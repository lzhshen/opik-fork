package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccount;
import com.opik.enterprise.workspace.domain.workspace.Membership;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.pl.ServiceAccountItem;
import com.opik.enterprise.workspace.pl.WorkspaceMember;
import com.opik.enterprise.workspace.south.port.MemberProfiles;
import com.opik.enterprise.workspace.south.port.MemberProfiles.MemberProfile;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Members and service accounts described the way every list shows them: by name, with the role's English name. */
@Component
class WorkspaceListings {

    private final MemberProfiles profiles;
    private final RoleRepository roles;

    WorkspaceListings(MemberProfiles profiles, RoleRepository roles) {
        this.profiles = profiles;
        this.roles = roles;
    }

    /** The memberships as list rows, in the given order. */
    List<WorkspaceMember> members(List<Membership> memberships) {
        Map<String, MemberProfile> known = profiles.of(memberships.stream().map(Membership::account).toList());
        return memberships.stream().map(membership -> member(membership, known.get(membership.account()))).toList();
    }

    WorkspaceMember member(Membership membership, MemberProfile profile) {
        String roleName = roles.findById(membership.roleId()).map(Role::name).orElse(membership.roleId());
        return new WorkspaceMember(membership.account(), profile.name(), profile.department(), membership.roleId(),
                roleName, membership.joinedAt(), profile.neverSignedIn());
    }

    /** The service accounts as list rows, each with its workspace's name and whether it is archived, looked up by id. */
    List<ServiceAccountItem> serviceAccounts(List<ServiceAccount> accounts, Map<String, Workspace> workspacesById) {
        Map<String, MemberProfile> requesters = profiles.of(
                accounts.stream().map(ServiceAccount::requestedBy).distinct().toList());
        return accounts.stream().map(account -> {
            MemberProfile requester = requesters.get(account.requestedBy());
            Workspace workspace = workspacesById.get(account.workspaceId());
            return new ServiceAccountItem(account.id(), account.name(), workspace.name().value(),
                    !workspace.isUsable(), account.role().roleId(), account.role().roleName(), account.purpose(), account.keyCount(),
                    account.lastUsedAt().orElse(null), account.status().name(), account.requestedBy(),
                    requester == null || requester.name() == null ? account.requestedBy() : requester.name());
        }).toList();
    }
}
