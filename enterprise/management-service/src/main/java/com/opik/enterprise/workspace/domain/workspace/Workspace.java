package com.opik.enterprise.workspace.domain.workspace;

import java.util.List;
import java.util.Optional;

/**
 * The workspace aggregate: the unit of data isolation and of membership. A person has at most one role in a
 * workspace; the role is recorded by id only.
 */
public final class Workspace {

    private final String id;
    private final WorkspaceName name;
    private final WorkspaceStatus status;
    private final List<Membership> members;

    private Workspace(String id, WorkspaceName name, WorkspaceStatus status, List<Membership> members) {
        this.id = id;
        this.name = name;
        this.status = status;
        this.members = List.copyOf(members);
    }

    /** Rebuilds a stored workspace. */
    public static Workspace of(String id, WorkspaceName name, WorkspaceStatus status, List<Membership> members) {
        return new Workspace(id, name, status, members);
    }

    public String id() {
        return id;
    }

    public WorkspaceName name() {
        return name;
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
}
