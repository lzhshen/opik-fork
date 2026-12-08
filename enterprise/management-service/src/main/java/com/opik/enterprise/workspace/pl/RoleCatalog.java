package com.opik.enterprise.workspace.pl;

import java.util.List;

/**
 * The admin console's roles and permission matrix ({@code listRoles}): every role, Manage, Write, Annotate, Read
 * first, and the 41 permission names in use, group by group in the order rules.md §1 lists them.
 */
public record RoleCatalog(List<RoleSummary> roles, List<PermissionEntry> permissions) {

    /**
     * One role. {@code kind} is {@code BUILT_IN} or {@code CUSTOM}; {@code baseRole} is the id of the role a custom
     * role starts from, {@code null} for the built-in ones; {@code description} is what a custom role is for, as
     * typed, {@code null} for the built-in ones (the page has their wording in both languages). {@code memberCount}
     * counts memberships (someone holding the role in two workspaces counts twice) and {@code workspaceCount} the
     * workspaces with at least one of them. {@code permissions} are the names the role grants, in catalog order.
     */
    public record RoleSummary(String id, String name, String kind, String baseRole, String description,
            int memberCount, int workspaceCount, List<String> permissions) {
    }

    /**
     * One permission name in use. {@code group} is {@code OBSERVABILITY}, {@code DEVELOPMENT}, {@code EVALUATION},
     * {@code PRODUCTION} or {@code WORKSPACE_MANAGEMENT}; {@code own} marks the five names the management service adds;
     * {@code managementOnly} the four only Manage holds.
     */
    public record PermissionEntry(String name, String group, boolean own, boolean managementOnly) {
    }
}
