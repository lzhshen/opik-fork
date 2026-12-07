package com.opik.enterprise.workspace.south.adapter;

import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/**
 * Roles stored in {@code workspace_role}. Only the four built-in roles exist so far (custom roles arrive with
 * US-ROLE-02); their rows anchor the membership foreign key and their permissions are defined by {@link Role}.
 */
@Repository
class MyBatisRoleRepository implements RoleRepository {

    private final WorkspaceMapper mapper;

    MyBatisRoleRepository(WorkspaceMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<Role> findById(String roleId) {
        return mapper.findRoleId(roleId).flatMap(Role::builtIn);
    }

    @Override
    public List<Role> findAll() {
        return Role.builtIns();
    }
}
