package com.opik.enterprise.workspace.south.adapter;

import com.opik.enterprise.workspace.domain.workspace.Membership;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceName;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceStatus;
import com.opik.enterprise.workspace.south.port.UsableWorkspace;
import com.opik.enterprise.workspace.south.port.WorkspaceRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class MyBatisWorkspaceRepository implements WorkspaceRepository {

    private final WorkspaceMapper mapper;

    MyBatisWorkspaceRepository(WorkspaceMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<Workspace> findByName(String name) {
        return mapper.findByName(name).map(row -> Workspace.of(row.id(), WorkspaceName.of(row.name()),
                WorkspaceStatus.valueOf(row.status()),
                mapper.findMembers(row.id()).stream()
                        .map(member -> new Membership(member.account(), member.roleId()))
                        .toList()));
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
}
