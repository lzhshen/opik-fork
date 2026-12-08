package com.opik.enterprise.workspace.south.adapter;

import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.south.adapter.RoleMapper.AdjustmentRow;
import com.opik.enterprise.workspace.south.adapter.RoleMapper.CustomRoleRow;
import com.opik.enterprise.workspace.domain.role.RoleInUseException;
import com.opik.enterprise.workspace.domain.role.RoleNameTakenException;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

/**
 * Roles stored in {@code workspace_role}. The four built-in rows anchor the membership foreign key and their
 * permissions are defined by {@link Role}; a custom row keeps its base role and the names it adds or removes in
 * {@code workspace_role_adjustment}.
 */
@Repository
class MyBatisRoleRepository implements RoleRepository {

    private static final String ADDED = "ADDED";
    private static final String REMOVED = "REMOVED";

    private final WorkspaceMapper workspaceMapper;
    private final RoleMapper mapper;

    MyBatisRoleRepository(WorkspaceMapper workspaceMapper, RoleMapper mapper) {
        this.workspaceMapper = workspaceMapper;
        this.mapper = mapper;
    }

    @Override
    public Optional<Role> findById(String roleId) {
        Optional<Role> builtIn = workspaceMapper.findRoleId(roleId).flatMap(Role::builtIn);
        if (builtIn.isPresent()) {
            return builtIn;
        }
        return mapper.findCustomById(roleId).stream().findFirst()
                .map(row -> rebuild(row, mapper.findAdjustmentsOf(roleId)));
    }

    @Override
    public List<Role> findAll() {
        Map<String, List<AdjustmentRow>> adjustments = mapper.findAdjustments().stream()
                .collect(Collectors.groupingBy(AdjustmentRow::roleId));
        return Stream.concat(Role.builtIns().stream(), mapper.findCustom().stream()
                        .map(row -> rebuild(row, adjustments.getOrDefault(row.id(), List.of()))))
                .toList();
    }

    @Override
    public boolean existsByName(String name) {
        return mapper.existsByName(name);
    }

    @Override
    public boolean existsByNameExcluding(String name, String roleId) {
        return mapper.existsByNameExcluding(name, roleId);
    }

    @Override
    public void add(Role role) {
        try {
            mapper.insertCustom(row(role));
        } catch (DuplicateKeyException e) {
            throw new RoleNameTakenException(role.name(), e);
        }
        insertAdjustments(role);
    }

    @Override
    public void replace(Role role) {
        try {
            mapper.updateCustom(row(role));
        } catch (DuplicateKeyException e) {
            throw new RoleNameTakenException(role.name(), e);
        }
        mapper.deleteAdjustmentsOf(role.id());
        insertAdjustments(role);
    }

    @Override
    public void remove(Role role) {
        try {
            // The adjustments go with the row (ON DELETE CASCADE).
            mapper.deleteCustom(role.id());
        } catch (DataIntegrityViolationException e) {
            // fk_workspace_member_role: someone was given the role after it was counted unused; at least one holds it.
            throw new RoleInUseException(1, e);
        }
    }

    private static CustomRoleRow row(Role role) {
        return new CustomRoleRow(role.id(), role.name(), role.baseRoleId().orElseThrow(), role.description());
    }

    private void insertAdjustments(Role role) {
        role.added().forEach(permission ->
                mapper.insertAdjustment(new AdjustmentRow(role.id(), permission.permissionName(), ADDED)));
        role.removed().forEach(permission ->
                mapper.insertAdjustment(new AdjustmentRow(role.id(), permission.permissionName(), REMOVED)));
    }

    private static Role rebuild(CustomRoleRow row, List<AdjustmentRow> adjustments) {
        return Role.defineCustom(row.id(), row.name(), row.description(), row.baseRoleId(),
                permissions(adjustments, ADDED), permissions(adjustments, REMOVED));
    }

    private static List<Permission> permissions(List<AdjustmentRow> adjustments, String adjustment) {
        return adjustments.stream()
                .filter(row -> row.adjustment().equals(adjustment))
                .map(row -> Permission.named(row.permission()))
                .flatMap(Optional::stream)
                .toList();
    }
}
