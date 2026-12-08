package com.opik.enterprise.workspace.domain.role;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A workspace role: a named set of permission names (rules.md §1). The four built-in roles Manage, Write, Annotate
 * and Read are defined here and cannot be changed; every name in them is listed explicitly through the catalog, so a
 * name Opik adds later is granted to nobody until it is put into the catalog. A custom role (rules.md §6) starts from
 * Write, Annotate or Read and adds or removes individual names.
 */
public final class Role {

    public static final String MANAGE_ID = "manage";
    public static final String WRITE_ID = "write";
    public static final String ANNOTATE_ID = "annotate";
    public static final String READ_ID = "read";

    private static final List<Role> BUILT_IN = List.of(
            builtIn(MANAGE_ID, "Manage", Permission::enabled),
            builtIn(WRITE_ID, "Write", permission -> permission.enabled() && !permission.managementOnly()),
            builtIn(ANNOTATE_ID, "Annotate", permission -> switch (permission) {
                case PROJECT_DATA_VIEW, TRACE_SPAN_THREAD_ANNOTATE, ANNOTATION_QUEUE_VIEW,
                        ANNOTATION_QUEUE_ANNOTATE -> true;
                default -> false;
            }),
            builtIn(READ_ID, "Read", permission -> permission.enabled() && permission.isView()));

    /** A custom role starts from one of these, never from Manage (rules.md §6). */
    private static final Set<String> BASES = Set.of(WRITE_ID, ANNOTATE_ID, READ_ID);

    /** The four default roles' names in both languages; no custom role may take one, in any letter case. */
    private static final Set<String> BUILT_IN_NAMES = Stream.concat(
                    BUILT_IN.stream().map(Role::name), Stream.of("管理", "读写", "标注", "只读"))
            .map(Role::comparable)
            .collect(Collectors.toUnmodifiableSet());

    private static final int NAME_MAX_LENGTH = 64;

    private final String id;
    private final String name;
    private final Kind kind;
    private final String baseRoleId;
    private final String description;
    private final Set<Permission> added;
    private final Set<Permission> removed;
    private final PermissionSet permissions;

    private Role(String id, String name, Kind kind, String baseRoleId, String description, Set<Permission> added,
            Set<Permission> removed, PermissionSet permissions) {
        this.id = id;
        this.name = name;
        this.kind = kind;
        this.baseRoleId = baseRoleId;
        this.description = description;
        this.added = added;
        this.removed = removed;
        this.permissions = permissions;
    }

    /** The built-in role with this id; empty for any other id. */
    public static Optional<Role> builtIn(String id) {
        return BUILT_IN.stream().filter(role -> role.id.equals(id)).findFirst();
    }

    public static List<Role> builtIns() {
        return BUILT_IN;
    }

    /**
     * A custom role (rules.md §6): the base role's names plus {@code added} minus {@code removed}. An adjustment that
     * only restates the base role (adding a name it already holds, removing one it lacks) is dropped.
     *
     * @throws InvalidRoleNameException when the name is blank or longer than 64 characters
     * @throws RoleNameTakenException when the name is a default role's, in Chinese or English
     * @throws InvalidBaseRoleException unless the base role is Write, Annotate or Read
     * @throws PermissionNotAdjustableException for a "workspace management" name or one not enabled
     */
    public static Role defineCustom(String id, String name, String description, String baseRoleId,
            Collection<Permission> added, Collection<Permission> removed) {
        String trimmedName = customName(name);
        Role base = baseRoleId != null && BASES.contains(baseRoleId) ? builtIn(baseRoleId).orElseThrow()
                : refuse(new InvalidBaseRoleException(baseRoleId));
        refuseUnadjustable(added);
        refuseUnadjustable(removed);
        Set<Permission> kept = only(added, permission -> !base.permissions.contains(permission));
        Set<Permission> dropped = only(removed, base.permissions::contains);
        return new Role(id, trimmedName, Kind.CUSTOM, base.id, description == null ? "" : description.trim(), kept,
                dropped, base.permissions.adjust(kept, dropped));
    }

    /**
     * A new custom role copied from {@code source} (rules.md §6). A copy of Manage starts from Write, so the four
     * "workspace management" names are left behind; a copy of another default role starts from it unchanged; a copy
     * of a custom role keeps its base role, adjustments and description. The admin console prefills its dialog the
     * same way.
     */
    public static Role copyOf(String id, String name, Role source) {
        if (source.kind == Kind.CUSTOM) {
            return defineCustom(id, name, source.description, source.baseRoleId, source.added, source.removed);
        }
        String base = source.id.equals(MANAGE_ID) ? WRITE_ID : source.id;
        return defineCustom(id, name, source.description, base, Set.of(), Set.of());
    }

    public String id() {
        return id;
    }

    /** English name, exactly {@code Manage / Write / Annotate / Read} for the built-ins; as typed for custom roles. */
    public String name() {
        return name;
    }

    public PermissionSet permissions() {
        return permissions;
    }

    public Kind kind() {
        return kind;
    }

    /** The role a custom role starts from; empty for the built-ins. */
    public Optional<String> baseRoleId() {
        return Optional.ofNullable(baseRoleId);
    }

    /** What a custom role is for, as typed; empty for the built-ins. */
    public String description() {
        return description;
    }

    /** Names a custom role holds beyond its base role. */
    public Set<Permission> added() {
        return Set.copyOf(added);
    }

    /** Names of the base role a custom role does not hold. */
    public Set<Permission> removed() {
        return Set.copyOf(removed);
    }

    /**
     * This custom role changed as a platform admin saved it (rules.md §6): the same id with the given name,
     * description, base role and adjustments, checked by the same rules as {@link #defineCustom}. Whoever holds the
     * role gets the new permissions with their next request. Whether another custom role already has the name is
     * for the caller to check.
     *
     * @throws BuiltInRoleImmutableException for a built-in role
     */
    public Role revise(String name, String description, String baseRoleId, Collection<Permission> added,
            Collection<Permission> removed) {
        refuseIfBuiltIn();
        return defineCustom(id, name, description, baseRoleId, added, removed);
    }

    /**
     * Whether this custom role may be deleted (rules.md §6), given how many memberships across all workspaces hold it.
     *
     * @throws BuiltInRoleImmutableException for a built-in role
     * @throws RoleInUseException while anyone holds it
     */
    public void retire(long membersUsing) {
        refuseIfBuiltIn();
        if (membersUsing > 0) {
            throw new RoleInUseException(membersUsing, null);
        }
    }

    private void refuseIfBuiltIn() {
        if (kind == Kind.BUILT_IN) {
            throw new BuiltInRoleImmutableException(id);
        }
    }

    private static String customName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw new InvalidRoleNameException(InvalidRoleNameException.Reason.REQUIRED);
        }
        if (trimmed.codePointCount(0, trimmed.length()) > NAME_MAX_LENGTH) {
            throw new InvalidRoleNameException(InvalidRoleNameException.Reason.TOO_LONG);
        }
        if (BUILT_IN_NAMES.contains(comparable(trimmed))) {
            throw new RoleNameTakenException(trimmed, null);
        }
        return trimmed;
    }

    private static String comparable(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    private static void refuseUnadjustable(Collection<Permission> permissions) {
        permissions.stream()
                .filter(permission -> !permission.enabled() || permission.managementOnly())
                .findFirst()
                .ifPresent(permission -> {
                    throw new PermissionNotAdjustableException(permission.permissionName());
                });
    }

    private static <T> T refuse(RuntimeException refusal) {
        throw refusal;
    }

    private static Set<Permission> only(Collection<Permission> permissions, Predicate<Permission> keep) {
        Set<Permission> kept = EnumSet.noneOf(Permission.class);
        permissions.stream().filter(keep).forEach(kept::add);
        return kept;
    }

    private static Role builtIn(String id, String name, Predicate<Permission> holds) {
        return new Role(id, name, Kind.BUILT_IN, null, "", Set.of(), Set.of(),
                PermissionSet.of(Arrays.stream(Permission.values()).filter(holds).toList()));
    }

    /** Built in by the system (Manage, Write, Annotate, Read) or defined by a platform admin. */
    public enum Kind {
        BUILT_IN, CUSTOM
    }
}
