package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.AccessDecision;
import com.opik.enterprise.workspace.domain.Requirement;
import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.domain.role.UnknownRoleException;
import com.opik.enterprise.workspace.domain.workspace.Candidate;
import com.opik.enterprise.workspace.domain.workspace.Membership;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.pl.AssignableRole;
import com.opik.enterprise.workspace.pl.MemberRemoved;
import com.opik.enterprise.workspace.pl.MemberRoleChanged;
import com.opik.enterprise.workspace.pl.MembersAdded;
import com.opik.enterprise.workspace.pl.MyPermissions;
import com.opik.enterprise.workspace.pl.WorkspaceMember;
import com.opik.enterprise.workspace.pl.WorkspaceOverview;
import com.opik.enterprise.workspace.south.port.MemberProfiles;
import com.opik.enterprise.workspace.south.port.MemberProfiles.MemberProfile;
import com.opik.enterprise.workspace.south.port.People;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import com.opik.enterprise.workspace.south.port.WorkspaceRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code listMembers} and {@code getMyPermissions} (US-MEM-01): who can reach a workspace, and what I may do there;
 * {@code addMembers} (US-MEM-02): putting people from the employee directory into it; {@code getWorkspaceSummary}
 * (US-OVW-01): what any member sees about it on the overview; {@code changeMemberRole} and {@code removeMember}
 * (US-MEM-03): changing what a member may do here, or taking them out; {@code listAssignableRoles} (US-ROLE-04): the
 * roles, custom ones included, a member may be given here.
 */
@Service
public class WorkspaceMembersAppService {

    private static final Requirement MANAGE_MEMBERS = Requirement.permissions(Set.of(Permission.MEMBER_MANAGE));

    private final WorkspaceGate gate;
    private final WorkspaceRepository workspaces;
    private final RoleRepository roles;
    private final MemberProfiles profiles;
    private final People people;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final AccessDecision accessDecision;
    private final WorkspaceListings listings;
    private final DisplayNames names;

    WorkspaceMembersAppService(WorkspaceGate gate, WorkspaceRepository workspaces, RoleRepository roles,
            MemberProfiles profiles, People people, ApplicationEventPublisher events, Clock clock,
            WorkspaceListings listings, DisplayNames names) {
        this.gate = gate;
        this.workspaces = workspaces;
        this.roles = roles;
        this.profiles = profiles;
        this.people = people;
        this.events = events;
        this.clock = clock;
        this.accessDecision = new AccessDecision(roles);
        this.listings = listings;
        this.names = names;
    }

    /** The members of the workspace, in the order they joined; only for whoever holds {@code member_manage} there. */
    @Transactional(readOnly = true)
    public Guarded<List<WorkspaceMember>> listMembers(String sessionToken, String workspaceName) {
        return gate.inWorkspace(sessionToken, workspaceName, MANAGE_MEMBERS, (subject, workspace) -> {
            return listings.members(workspace.members());
        });
    }

    /**
     * The roles a member may be given here: Manage, Write, Annotate, Read, then every custom role (they are shared by
     * all workspaces); only for whoever holds {@code member_manage} there.
     */
    @Transactional(readOnly = true)
    public Guarded<List<AssignableRole>> listAssignableRoles(String sessionToken, String workspaceName) {
        return gate.inWorkspace(sessionToken, workspaceName, MANAGE_MEMBERS, (subject, workspace) ->
                roles.findAll().stream()
                        .map(role -> new AssignableRole(role.id(), role.name(), role.kind().name(),
                                role.kind() == Role.Kind.CUSTOM ? role.description() : null))
                        .toList());
    }

    /**
     * {@code addMembers}: whoever holds {@code member_manage} here puts these accounts into the workspace, all with
     * the same role, from now on. {@link MembersAdded} is published in the same transaction. Returns the new members.
     *
     * @throws UnknownRoleException when no role has this id
     * @throws com.opik.enterprise.workspace.south.port.PeopleUnavailableException when the employee directory cannot
     *         be reached, so nobody is added
     * @throws com.opik.enterprise.workspace.domain.workspace.NoOneToAddException and the other refusals of
     *         {@link Workspace#addMembers}; any refusal adds nobody
     */
    @Transactional
    public Guarded<List<WorkspaceMember>> addMembers(String sessionToken, String workspaceName, List<String> accounts,
            String roleId) {
        return gate.inWorkspace(sessionToken, workspaceName, MANAGE_MEMBERS, (subject, workspace) -> {
            Role role = Optional.ofNullable(roleId).flatMap(roles::findById)
                    .orElseThrow(() -> new UnknownRoleException(roleId));
            List<Candidate> candidates = accounts == null || accounts.isEmpty() ? List.of()
                    : people.lookup(accounts).stream()
                            .map(person -> new Candidate(person.account(), person.employee(), person.platformAdmin()))
                            .toList();
            Instant now = clock.instant();
            List<Membership> added = workspace.addMembers(candidates, role.id(), now);
            workspaces.addMembers(workspace, added);
            List<String> addedAccounts = added.stream().map(Membership::account).toList();
            events.publishEvent(new MembersAdded(workspace.id(), workspace.name().value(), addedAccounts,
                    names.ofPeople(addedAccounts), role.id(), role.name(), subject.account(),
                    names.ofPerson(subject.account()), now));
            Map<String, MemberProfile> known = profiles.of(addedAccounts);
            return added.stream().map(membership -> toMember(membership, known.get(membership.account()))).toList();
        });
    }

    /**
     * {@code changeMemberRole}: whoever holds {@code member_manage} here gives the member another role, effective on
     * their next request. {@link MemberRoleChanged} is published in the same transaction. Returns the changed member.
     *
     * @throws UnknownRoleException when no role has this id
     * @throws com.opik.enterprise.workspace.domain.workspace.MemberNotFoundException and the other refusals of
     *         {@link Workspace#changeMemberRole}; a refusal changes nothing
     */
    @Transactional
    public Guarded<WorkspaceMember> changeMemberRole(String sessionToken, String workspaceName, String account,
            String roleId) {
        return gate.inWorkspace(sessionToken, workspaceName, MANAGE_MEMBERS, (subject, workspace) -> {
            Role role = Optional.ofNullable(roleId).flatMap(roles::findById)
                    .orElseThrow(() -> new UnknownRoleException(roleId));
            Optional<String> previousRoleId = workspace.roleOf(account);
            Membership changed = workspace.changeMemberRole(subject.account(), subject.countsAsManager(), account,
                    role.id());
            workspaces.saveMember(workspace.id(), changed);
            events.publishEvent(new MemberRoleChanged(workspace.id(), workspace.name().value(), account,
                    names.ofPerson(account), previousRoleId.orElseThrow(), names.ofRole(previousRoleId.orElseThrow()),
                    role.id(), role.name(), subject.account(), names.ofPerson(subject.account()), clock.instant()));
            return toMember(changed, profiles.of(List.of(account)).get(account));
        });
    }

    /**
     * {@code removeMember}: whoever holds {@code member_manage} here takes the member out; they lose access on their
     * next request, and what they created stays. {@link MemberRemoved} is published in the same transaction.
     *
     * @throws com.opik.enterprise.workspace.domain.workspace.MemberNotFoundException and the other refusals of
     *         {@link Workspace#removeMember}; a refusal changes nothing
     */
    @Transactional
    public Guarded<Void> removeMember(String sessionToken, String workspaceName, String account) {
        return gate.inWorkspace(sessionToken, workspaceName, MANAGE_MEMBERS, (subject, workspace) -> {
            workspace.removeMember(subject.account(), subject.countsAsManager(), account);
            workspaces.removeMember(workspace.id(), account);
            events.publishEvent(new MemberRemoved(workspace.id(), workspace.name().value(), account,
                    names.ofPerson(account), subject.account(), names.ofPerson(subject.account()), clock.instant()));
            return null;
        });
    }

    /** The role I act with in the workspace and its permission names; for anyone who can enter it. */
    @Transactional(readOnly = true)
    public Guarded<MyPermissions> getMyPermissions(String sessionToken, String workspaceName) {
        return gate.inWorkspace(sessionToken, workspaceName, Requirement.member(), (subject, workspace) -> {
            return MyPermissionsAppService.of(accessDecision.roleOf(subject, workspace).orElseThrow());
        });
    }

    /**
     * The workspace's creation date, number of members and its managers by name and department; for anyone who can
     * enter it. Managers are described like the member list, so the directory being down does not fail the overview.
     */
    @Transactional(readOnly = true)
    public Guarded<WorkspaceOverview> getWorkspaceSummary(String sessionToken, String workspaceName) {
        return gate.inWorkspace(sessionToken, workspaceName, Requirement.member(), (subject, workspace) -> {
            Map<String, MemberProfile> known = profiles.of(workspace.managers());
            return new WorkspaceOverview(workspace.name().value(), workspace.createdAt(), workspace.members().size(),
                    workspace.managers().stream()
                            .map(account -> toManager(account, known.get(account)))
                            .toList());
        });
    }

    private static WorkspaceOverview.Manager toManager(String account, MemberProfile profile) {
        return profile == null
                ? new WorkspaceOverview.Manager(account, null, null)
                : new WorkspaceOverview.Manager(account, profile.name(), profile.department());
    }
    private WorkspaceMember toMember(Membership membership, MemberProfile profile) {
        return listings.member(membership, profile);
    }
}
