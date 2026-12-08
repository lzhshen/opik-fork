package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.domain.role.PermissionNotAdjustableException;
import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.domain.role.UnknownRoleException;
import com.opik.enterprise.workspace.pl.CustomRoleCreated;
import com.opik.enterprise.workspace.pl.CustomRoleDeleted;
import com.opik.enterprise.workspace.pl.CustomRoleRevised;
import com.opik.enterprise.workspace.pl.NewCustomRole;
import com.opik.enterprise.workspace.pl.RoleCatalog;
import com.opik.enterprise.workspace.pl.RoleCatalog.PermissionEntry;
import com.opik.enterprise.workspace.pl.RoleCatalog.RoleSummary;
import com.opik.enterprise.workspace.domain.role.RoleNameTakenException;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import com.opik.enterprise.workspace.south.port.RoleUsage;
import com.opik.enterprise.workspace.south.port.WorkspaceRepository;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The admin console's roles (US-ROLE-*). */
@Service
public class RoleAppService {

    private final RoleRepository roles;
    private final WorkspaceRepository workspaces;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final DisplayNames names;

    RoleAppService(RoleRepository roles, WorkspaceRepository workspaces, ApplicationEventPublisher events,
            Clock clock, DisplayNames names) {
        this.roles = roles;
        this.workspaces = workspaces;
        this.events = events;
        this.clock = clock;
        this.names = names;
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
     * A platform admin creates a custom role ({@code createCustomRole}); copying a role arrives the same way.
     * {@link CustomRoleCreated} is published in the same transaction.
     *
     * @throws com.opik.enterprise.workspace.domain.role.InvalidBaseRoleException unless the base role is Write,
     *         Annotate or Read
     * @throws PermissionNotAdjustableException for a "workspace management" name, one not enabled or one outside the
     *         catalog
     * @throws RoleNameTakenException when another role already has the name
     */
    @Transactional
    public RoleSummary createCustomRole(String operatorAccount, NewCustomRole draft) {
        Role role = Role.defineCustom(UUID.randomUUID().toString(), draft.name(), draft.description(),
                draft.baseRole(), permissions(draft.added()), permissions(draft.removed()));
        if (roles.existsByName(role.name())) {
            throw new RoleNameTakenException(role.name(), null);
        }
        roles.add(role);
        events.publishEvent(new CustomRoleCreated(role.id(), role.name(), role.baseRoleId().orElseThrow(),
                names.ofRole(role.baseRoleId().orElseThrow()), operatorAccount, names.ofPerson(operatorAccount),
                clock.instant()));
        return summary(role, RoleUsage.NONE);
    }

    /**
     * A platform admin saves changes to a custom role ({@code reviseCustomRole}). Nothing caches what a role grants,
     * so whoever holds it gets the new permissions with their next request. {@link CustomRoleRevised} is published
     * in the same transaction.
     *
     * @throws UnknownRoleException when no role has this id
     * @throws com.opik.enterprise.workspace.domain.role.BuiltInRoleImmutableException for a built-in role
     * @throws RoleNameTakenException when another role already has the name
     */
    @Transactional
    public RoleSummary reviseCustomRole(String operatorAccount, String roleId, NewCustomRole draft) {
        Role revised = find(roleId).revise(draft.name(), draft.description(), draft.baseRole(),
                permissions(draft.added()), permissions(draft.removed()));
        if (roles.existsByNameExcluding(revised.name(), roleId)) {
            throw new RoleNameTakenException(revised.name(), null);
        }
        roles.replace(revised);
        events.publishEvent(new CustomRoleRevised(roleId, revised.name(), revised.baseRoleId().orElseThrow(),
                names.ofRole(revised.baseRoleId().orElseThrow()), operatorAccount, names.ofPerson(operatorAccount),
                clock.instant()));
        return summary(revised, workspaces.countRoleUsage().getOrDefault(roleId, RoleUsage.NONE));
    }

    /**
     * A platform admin deletes a custom role nobody holds in any workspace ({@code deleteCustomRole}).
     * {@link CustomRoleDeleted} is published in the same transaction.
     *
     * @throws UnknownRoleException when no role has this id
     * @throws com.opik.enterprise.workspace.domain.role.BuiltInRoleImmutableException for a built-in role
     * @throws com.opik.enterprise.workspace.domain.role.RoleInUseException while members hold it
     */
    @Transactional
    public void deleteCustomRole(String operatorAccount, String roleId) {
        Role role = find(roleId);
        role.retire(workspaces.countRoleUsage().getOrDefault(roleId, RoleUsage.NONE).members());
        roles.remove(role);
        events.publishEvent(new CustomRoleDeleted(roleId, role.name(), role.baseRoleId().orElseThrow(),
                names.ofRole(role.baseRoleId().orElseThrow()), operatorAccount, names.ofPerson(operatorAccount),
                clock.instant()));
    }

    private Role find(String roleId) {
        return roles.findById(roleId).orElseThrow(() -> new UnknownRoleException(roleId));
    }

    private static List<Permission> permissions(List<String> names) {
        return names.stream()
                .map(name -> Permission.named(name).orElseThrow(() -> new PermissionNotAdjustableException(name)))
                .toList();
    }

    private static RoleSummary summary(Role role, RoleUsage usage) {
        List<String> granted = Permission.inUse().stream()
                .filter(role.permissions()::contains)
                .map(Permission::permissionName)
                .toList();
        String description = role.kind() == Role.Kind.CUSTOM ? role.description() : null;
        return new RoleSummary(role.id(), role.name(), role.kind().name(), role.baseRoleId().orElse(null),
                description, usage.members(), usage.workspaces(), granted);
    }

    private static PermissionEntry entry(Permission permission) {
        return new PermissionEntry(permission.permissionName(), permission.group().name(), permission.own(),
                permission.managementOnly());
    }
}
