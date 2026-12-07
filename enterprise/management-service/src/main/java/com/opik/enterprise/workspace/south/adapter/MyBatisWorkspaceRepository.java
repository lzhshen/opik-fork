package com.opik.enterprise.workspace.south.adapter;

import com.opik.enterprise.workspace.domain.workspace.Membership;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceName;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceStatus;
import com.opik.enterprise.workspace.south.port.RoleUsage;
import com.opik.enterprise.workspace.south.port.UsableWorkspace;
import com.opik.enterprise.workspace.south.port.WorkspaceNameTakenException;
import com.opik.enterprise.workspace.south.port.WorkspaceRepository;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

@Repository
class MyBatisWorkspaceRepository implements WorkspaceRepository {

    private final WorkspaceMapper mapper;

    MyBatisWorkspaceRepository(WorkspaceMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<Workspace> findByName(String name) {
        return mapper.findByName(name).map(this::rebuild);
    }

    @Override
    public Optional<Workspace> findById(String id) {
        return mapper.findById(id).map(this::rebuild);
    }

    @Override
    public List<Workspace> findAll() {
        return mapper.findAll().stream().map(this::rebuild).toList();
    }

    @Override
    public void add(Workspace workspace) {
        try {
            mapper.insertWorkspace(new WorkspaceMapper.WorkspaceRow(workspace.id(), workspace.name().value(),
                    workspace.status().name(), workspace.createdAt(), workspace.archivedAt().orElse(null)));
        } catch (DuplicateKeyException e) {
            throw new WorkspaceNameTakenException(workspace.name().value(), e);
        }
        insertMembers(workspace, workspace.members());
    }

    @Override
    public void saveStatus(Workspace workspace) {
        mapper.updateStatus(workspace.id(), workspace.status().name(), workspace.archivedAt().orElse(null));
    }

    @Override
    public long countOtherUsable(String id) {
        return mapper.countOtherActive(id);
    }

    @Override
    public void addMembers(Workspace workspace, List<Membership> added) {
        insertMembers(workspace, added);
    }

    private void insertMembers(Workspace workspace, List<Membership> memberships) {
        memberships.forEach(member -> mapper.insertMember(workspace.id(), member.account(), member.roleId(),
                member.joinedAt()));
    }

    @Override
    public void saveMember(String workspaceId, Membership member) {
        mapper.upsertMember(workspaceId, member.account(), member.roleId(), member.joinedAt());
    }

    @Override
    public void removeMember(String workspaceId, String account) {
        mapper.deleteMember(workspaceId, account);
    }

    @Override
    public List<WorkspaceName> findUsableNames() {
        return mapper.findActiveNames().stream().map(WorkspaceName::of).toList();
    }

    @Override
    public List<UsableWorkspace> findUsableWithRoleOf(String account) {
        return mapper.findActiveWithRoleOf(account).stream()
                .map(row -> new UsableWorkspace(WorkspaceName.of(row.name()), row.roleName()))
                .toList();
    }

    @Override
    public Map<String, Integer> countUsableWorkspacesOf(Collection<String> accounts) {
        if (accounts.isEmpty()) {
            return Map.of();
        }
        return mapper.countActiveWorkspacesOf(accounts).stream()
                .collect(Collectors.toMap(WorkspaceMapper.WorkspaceCountRow::account,
                        WorkspaceMapper.WorkspaceCountRow::workspaces));
    }

    @Override
    public Map<String, RoleUsage> countRoleUsage() {
        return mapper.countRoleUsage().stream().collect(Collectors.toMap(WorkspaceMapper.RoleUsageRow::roleId,
                row -> new RoleUsage(row.members(), row.workspaces())));
    }

    private Workspace rebuild(WorkspaceMapper.WorkspaceRow row) {
        return Workspace.of(row.id(), WorkspaceName.of(row.name()), WorkspaceStatus.valueOf(row.status()),
                row.createdAt(), row.archivedAt(),
                mapper.findMembers(row.id()).stream()
                        .map(member -> new Membership(member.account(), member.roleId(), member.joinedAt()))
                        .toList());
    }
}
