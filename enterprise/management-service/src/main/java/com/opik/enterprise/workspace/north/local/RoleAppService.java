package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.domain.role.UnknownRoleException;
import com.opik.enterprise.workspace.pl.RoleCatalog;
import com.opik.enterprise.workspace.pl.RoleCatalog.PermissionEntry;
import com.opik.enterprise.workspace.pl.RoleCatalog.RoleSummary;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import com.opik.enterprise.workspace.south.port.RoleUsage;
import com.opik.enterprise.workspace.south.port.WorkspaceRepository;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The admin console's roles (US-ROLE-*). */
@Service
public class RoleAppService {

    private final RoleRepository roles;
    private final WorkspaceRepository workspaces;

    RoleAppService(RoleRepository roles, WorkspaceRepository workspaces) {
        this.roles = roles;
        this.workspaces = workspaces;
    }

    /** Every role with how many use it, and the permission names in use ({@code listRoles}). */
    @Transactional(readOnly = true)
    public RoleCatalog listRoles() {
        Map<String, RoleUsage> usage = workspaces.countRoleUsage();
        return new RoleCatalog(
                roles.findAll().stream()
                        .map(role -> summary(role, usage.getOrDefault(role.id(), RoleUsage.NONE)))
                        .toList(),
                Permission.inUse().stream().map(RoleAppService::entry).toList());
    }

    /**
     * Changing a role. The four built-in roles refuse; nothing is changed.
     *
     * @throws UnknownRoleException when no role has this id
     * @throws com.opik.enterprise.workspace.domain.role.BuiltInRoleImmutableException for a built-in role
     */
    @Transactional
    public void reviseRole(String roleId) {
        find(roleId).revise();
    }

    /**
     * Deleting a role. The four built-in roles refuse; nothing is deleted.
     *
     * @throws UnknownRoleException when no role has this id
     * @throws com.opik.enterprise.workspace.domain.role.BuiltInRoleImmutableException for a built-in role
     */
    @Transactional
    public void deleteRole(String roleId) {
        find(roleId).retire();
    }

    private Role find(String roleId) {
        return roles.findById(roleId).orElseThrow(() -> new UnknownRoleException(roleId));
    }

    private static RoleSummary summary(Role role, RoleUsage usage) {
        List<String> granted = Permission.inUse().stream()
                .filter(permission -> role.permissions().permissions().contains(permission))
                .map(Permission::permissionName)
                .toList();
        return new RoleSummary(role.id(), role.name(), role.kind().name(), null, usage.members(),
                usage.workspaces(), granted);
    }

    private static PermissionEntry entry(Permission permission) {
        return new PermissionEntry(permission.permissionName(), permission.group().name(), permission.own(),
                permission.managementOnly());
    }
}
