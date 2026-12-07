package com.opik.enterprise.workspace.south.port;

import com.opik.enterprise.workspace.domain.workspace.Membership;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceName;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Where workspaces and their memberships are kept. */
public interface WorkspaceRepository {

    Optional<Workspace> findByName(String name);

    Optional<Workspace> findById(String id);

    /** Every workspace, archived ones after the others, each group oldest first (ties by name). */
    List<Workspace> findAll();

    /**
     * Stores a newly created workspace and its members.
     *
     * @throws WorkspaceNameTakenException when another workspace got the name first (the unique index)
     */
    void add(Workspace workspace);

    /** Stores whether the workspace is archived and since when; its members are left as they are. */
    void saveStatus(Workspace workspace);

    /** How many workspaces other than this one are not archived. */
    long countOtherUsable(String id);

    /** Stores memberships just added to an existing workspace, each with the moment it began. */
    void addMembers(Workspace workspace, List<Membership> added);

    /**
     * Stores one person's membership of a workspace: adds it when they are not a member yet, otherwise changes their
     * role and keeps the moment they joined.
     */
    void saveMember(String workspaceId, Membership member);

    /** Ends one person's membership of a workspace; nothing they created and nothing about them is deleted. */
    void removeMember(String workspaceId, String account);

    /** Every workspace that is not archived, oldest first (ties by name). */
    List<WorkspaceName> findUsableNames();

    /**
     * The workspaces this account is a member of that are not archived, oldest first (ties by name), each with the
     * name of the role the account holds there.
     */
    List<UsableWorkspace> findUsableWithRoleOf(String account);

    /** In how many non-archived workspaces each of these accounts is a member; accounts in none are left out. */
    Map<String, Integer> countUsableWorkspacesOf(Collection<String> accounts);

    /** How many use each role, by role id; roles nobody holds are left out. */
    Map<String, RoleUsage> countRoleUsage();
}
