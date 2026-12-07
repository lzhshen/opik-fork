package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.pl.RoleCatalog;
import com.opik.enterprise.workspace.pl.RoleCatalog.PermissionEntry;
import com.opik.enterprise.workspace.pl.RoleCatalog.RoleSummary;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The admin console's roles (US-ROLE-*). */
@Service
public class RoleAppService {

    private final RoleRepository roles;

    RoleAppService(RoleRepository roles) {
        this.roles = roles;
    }

    /** Every role with how many use it, and the permission names in use ({@code listRoles}). */
    @Transactional(readOnly = true)
    public RoleCatalog listRoles() {
        return new RoleCatalog(
                roles.findAll().stream().map(RoleAppService::summary).toList(),
                Permission.inUse().stream().map(RoleAppService::entry).toList());
    }

    private static RoleSummary summary(Role role) {
        List<String> granted = Permission.inUse().stream()
                .filter(permission -> role.permissions().permissions().contains(permission))
                .map(Permission::permissionName)
                .toList();
        return new RoleSummary(role.id(), role.name(), role.kind().name(), null, 0, 0, granted);
    }

    private static PermissionEntry entry(Permission permission) {
        return new PermissionEntry(permission.permissionName(), permission.group().name(), permission.own(),
                permission.managementOnly());
    }
}
