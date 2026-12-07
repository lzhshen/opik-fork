package com.opik.enterprise.workspace.domain.workspace;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The workspace aggregate: the unit of data isolation and of membership. A person has at most one role in a
 * workspace; the role is recorded by id only.
 */
public final class Workspace {

    private static final String MANAGE = "manage";

    private final String id;
    private final WorkspaceName name;
    private final WorkspaceStatus status;
    private final Instant createdAt;
    private final List<Membership> members;

    private Workspace(String id, WorkspaceName name, WorkspaceStatus status, Instant createdAt,
            List<Membership> members) {
        this.id = id;
        this.name = name;
        this.status = status;
        this.createdAt = createdAt;
        this.members = List.copyOf(members);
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
        return new Workspace(id, name, WorkspaceStatus.ACTIVE, createdAt, firstManager
                .map(manager -> List.of(new Membership(manager.account(), MANAGE, createdAt)))
                .orElse(List.of()));
    }

    /** Rebuilds a stored workspace. */
    public static Workspace of(String id, WorkspaceName name, WorkspaceStatus status, Instant createdAt,
            List<Membership> members) {
        return new Workspace(id, name, status, createdAt, members);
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
        return members;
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
        return new Workspace(id, name, status, createdAt, changed);
    }
}
