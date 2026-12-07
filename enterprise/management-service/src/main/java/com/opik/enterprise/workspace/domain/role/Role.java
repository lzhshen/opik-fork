package com.opik.enterprise.workspace.domain.role;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * A workspace role: a named set of permission names (rules.md §1). The four built-in roles Manage, Write, Annotate
 * and Read are defined here and cannot be changed; every name in them is listed explicitly through the catalog, so a
 * name Opik adds later is granted to nobody until it is put into the catalog.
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

    private final String id;
    private final String name;
    private final PermissionSet permissions;

    private Role(String id, String name, PermissionSet permissions) {
        this.id = id;
        this.name = name;
        this.permissions = permissions;
    }

    /** The built-in role with this id; empty for any other id. */
    public static Optional<Role> builtIn(String id) {
        return BUILT_IN.stream().filter(role -> role.id.equals(id)).findFirst();
    }

    public static List<Role> builtIns() {
        return BUILT_IN;
    }

    public String id() {
        return id;
    }

    /** English name, exactly {@code Manage / Write / Annotate / Read} for the built-ins. */
    public String name() {
        return name;
    }

    public PermissionSet permissions() {
        return permissions;
    }

    private static Role builtIn(String id, String name, Predicate<Permission> holds) {
        return new Role(id, name, PermissionSet.of(Arrays.stream(Permission.values()).filter(holds).toList()));
    }
}
