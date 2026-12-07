package com.opik.enterprise.workspace.domain.workspace;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

/**
 * The workspace aggregate: the unit of data isolation and of membership. A person has at most one role in a
 * workspace; the role is recorded by id only.
 */
public final class Workspace {

    private static final String MANAGE = "manage";
    private static final String WRITE = "write";

    private final String id;
    private final WorkspaceName name;
    private final WorkspaceStatus status;
    private final Instant createdAt;
    private final Instant archivedAt;
    private final List<Membership> members;

    private Workspace(String id, WorkspaceName name, WorkspaceStatus status, Instant createdAt, Instant archivedAt,
            List<Membership> members) {
        this.id = id;
        this.name = name;
        this.status = status;
        this.createdAt = createdAt;
        this.archivedAt = archivedAt;
        this.members = new ArrayList<>(members);
    }

    /**
     * {@code createWorkspace}: a new, unarchived workspace; the first manager, if any, joins it as Manage.
     *
     * @throws CandidateNotAdmissibleException when the first manager is not an employee or is a platform admin; the
     *         whole creation is refused
     */
    public static Workspace create(String id, WorkspaceName name, Optional<Candidate> firstManager,
            Instant createdAt) {
        firstManager.filter(manager -> !manager.admissible()).ifPresent(manager -> {
            throw new CandidateNotAdmissibleException(manager.account());
        });
        return new Workspace(id, name, WorkspaceStatus.ACTIVE, createdAt, null, firstManager
                .map(manager -> List.of(new Membership(manager.account(), MANAGE, createdAt)))
                .orElse(List.of()));
    }

    /** Rebuilds a stored workspace that has never been archived, or whose archiving moment is not needed. */
    public static Workspace of(String id, WorkspaceName name, WorkspaceStatus status, Instant createdAt,
            List<Membership> members) {
        return of(id, name, status, createdAt, null, members);
    }

    /** Rebuilds a stored workspace; {@code archivedAt} is null unless it is archived. */
    public static Workspace of(String id, WorkspaceName name, WorkspaceStatus status, Instant createdAt,
            Instant archivedAt, List<Membership> members) {
        return new Workspace(id, name, status, createdAt, status == WorkspaceStatus.ARCHIVED ? archivedAt : null,
                members);
    }

    public String id() {
        return id;
    }

    public WorkspaceName name() {
        return name;
    }

    public WorkspaceStatus status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }

    /** When it was archived; empty while it is in use. */
    public Optional<Instant> archivedAt() {
        return Optional.ofNullable(archivedAt);
    }

    /** The accounts holding Manage here; a workspace may have none. */
    public List<String> managers() {
        return members.stream().filter(member -> MANAGE.equals(member.roleId())).map(Membership::account).toList();
    }

    /** Not archived: an archived workspace is closed to everyone, platform admins included. */
    public boolean isUsable() {
        return status == WorkspaceStatus.ACTIVE;
    }

    /** Everyone who belongs here, in the order they joined. Platform admins are never members (rule 1). */
    public List<Membership> members() {
        return List.copyOf(members);
    }

    /**
     * {@code addMembers} (rule 3): everyone named joins with the same role from {@code joinedAt}; naming someone twice
     * adds them once. Returns the new memberships in the order named.
     *
     * @throws WorkspaceArchivedException when the workspace is archived
     * @throws NoOneToAddException when nobody is named
     * @throws MemberAlreadyInWorkspaceException when someone named already belongs here
     * @throws CandidateNotAdmissibleException when someone named is not an employee or is a platform admin
     *         <p>Any refusal refuses the whole batch: nobody joins.
     */
    public List<Membership> addMembers(List<Candidate> candidates, String roleId, Instant joinedAt) {
        if (!isUsable()) {
            throw new WorkspaceArchivedException(name.value());
        }
        LinkedHashMap<String, Candidate> named = new LinkedHashMap<>();
        candidates.forEach(candidate -> named.putIfAbsent(candidate.account(), candidate));
        if (named.isEmpty()) {
            throw new NoOneToAddException();
        }
        named.values().forEach(candidate -> {
            if (roleOf(candidate.account()).isPresent()) {
                throw new MemberAlreadyInWorkspaceException(candidate.account());
            }
            if (!candidate.admissible()) {
                throw new CandidateNotAdmissibleException(candidate.account());
            }
        });
        List<Membership> added = named.keySet().stream()
                .map(account -> new Membership(account, roleId, joinedAt))
                .toList();
        members.addAll(added);
        return added;
    }

    /** The id of the role this account holds here; empty when the account is not a member. */
    public Optional<String> roleOf(String account) {
        return members.stream()
                .filter(membership -> membership.account().equals(account))
                .map(Membership::roleId)
                .findFirst();
    }

    /**
     * {@code assignManager}: someone who is not a member yet joins as Manage; a member holding another role is changed
     * to Manage and keeps the moment they joined. A workspace may have several managers.
     *
     * @return the workspace with the new manager; this one is left as it was
     * @throws WorkspaceArchivedException when the workspace is archived
     * @throws CandidateNotAdmissibleException when the person is not an employee or is a platform admin
     * @throws AlreadyManagerException when the person already manages this workspace
     */
    public Workspace assignManager(Candidate candidate, Instant now) {
        if (!isUsable()) {
            throw new WorkspaceArchivedException(name.value());
        }
        if (!candidate.admissible()) {
            throw new CandidateNotAdmissibleException(candidate.account());
        }
        if (roleOf(candidate.account()).filter(MANAGE::equals).isPresent()) {
            throw new AlreadyManagerException(candidate.account());
        }
        List<Membership> changed = new ArrayList<>(members.stream()
                .map(member -> member.account().equals(candidate.account())
                        ? new Membership(member.account(), MANAGE, member.joinedAt())
                        : member)
                .toList());
        if (roleOf(candidate.account()).isEmpty()) {
            changed.add(new Membership(candidate.account(), MANAGE, now));
        }
        return new Workspace(id, name, status, createdAt, archivedAt, changed);
    }

    /**
     * {@code archiveWorkspace} (rule 2): nobody can enter it any more and its service account keys stop working, while
     * its members, service accounts and data stay as they are.
     *
     * @param othersActive how many other workspaces are not archived; at least one must stay in use
     * @return the archived workspace; this one is left as it was
     * @throws WorkspaceArchivedException when it is already archived
     * @throws LastActiveWorkspaceException when it is the last workspace in use
     */
    public Workspace archive(long othersActive, Instant at) {
        if (!isUsable()) {
            throw new WorkspaceArchivedException(name.value());
        }
        if (othersActive < 1) {
            throw new LastActiveWorkspaceException(name.value());
        }
        return new Workspace(id, name, WorkspaceStatus.ARCHIVED, createdAt, at, members);
    }

    /**
     * {@code restoreWorkspace} (rule 2): it is in use again, with the members, roles and service accounts it had.
     *
     * @return the restored workspace; this one is left as it was
     * @throws WorkspaceNotArchivedException when it is not archived
     */
    public Workspace restore() {
        if (isUsable()) {
            throw new WorkspaceNotArchivedException(name.value());
        }
        return new Workspace(id, name, WorkspaceStatus.ACTIVE, createdAt, null, members);
    }

    /**
     * {@code revokeManager} (rule 2): a platform admin takes Manage away from a manager, who stays a member with Write
     * and keeps the moment they joined. The last manager may be revoked too, leaving the workspace without one.
     *
     * @return the changed membership
     * @throws WorkspaceArchivedException when the workspace is archived
     * @throws NotAManagerException when the account does not manage this workspace
     */
    public Membership revokeManager(String account) {
        if (!isUsable()) {
            throw new WorkspaceArchivedException(name.value());
        }
        Membership manager = members.stream()
                .filter(member -> member.account().equals(account) && MANAGE.equals(member.roleId()))
                .findFirst().orElseThrow(() -> new NotAManagerException(account));
        Membership revoked = new Membership(account, WRITE, manager.joinedAt());
        members.set(members.indexOf(manager), revoked);
        return revoked;
    }

    /**
     * {@code changeMemberRole} (rule 3): the member now holds {@code roleId} and keeps the moment they joined.
     *
     * @param byPlatformAdmin whether the operator is a platform admin who entered the workspace; only they may leave it
     *        without a manager (rule 2)
     * @return the changed membership
     * @throws WorkspaceArchivedException when the workspace is archived
     * @throws MemberNotFoundException when the account is not a member here
     * @throws CannotModifySelfException when the operator is changing their own role
     * @throws LastManagerException when this would demote the last manager and the operator is not a platform admin
     */
    public Membership changeMemberRole(String operatorAccount, boolean byPlatformAdmin, String account,
            String roleId) {
        Membership current = memberToModify(operatorAccount, account);
        if (!MANAGE.equals(roleId)) {
            keepAManager(byPlatformAdmin, current);
        }
        Membership changed = new Membership(account, roleId, current.joinedAt());
        members.set(members.indexOf(current), changed);
        return changed;
    }

    /**
     * {@code removeMember} (rule 3): the person leaves the workspace at once; what they created stays where it is.
     *
     * @param byPlatformAdmin whether the operator is a platform admin who entered the workspace (rule 2)
     * @return the membership that ended
     * @throws WorkspaceArchivedException when the workspace is archived
     * @throws MemberNotFoundException when the account is not a member here
     * @throws CannotModifySelfException when the operator is removing themselves
     * @throws LastManagerException when this would remove the last manager and the operator is not a platform admin
     */
    public Membership removeMember(String operatorAccount, boolean byPlatformAdmin, String account) {
        Membership leaving = memberToModify(operatorAccount, account);
        keepAManager(byPlatformAdmin, leaving);
        members.remove(leaving);
        return leaving;
    }

    private Membership memberToModify(String operatorAccount, String account) {
        if (!isUsable()) {
            throw new WorkspaceArchivedException(name.value());
        }
        Membership member = members.stream().filter(candidate -> candidate.account().equals(account)).findFirst()
                .orElseThrow(() -> new MemberNotFoundException(account));
        if (account.equals(operatorAccount)) {
            throw new CannotModifySelfException(account);
        }
        return member;
    }

    private void keepAManager(boolean byPlatformAdmin, Membership leaving) {
        if (!byPlatformAdmin && MANAGE.equals(leaving.roleId()) && managers().size() <= 1) {
            throw new LastManagerException(leaving.account());
        }
    }
}
