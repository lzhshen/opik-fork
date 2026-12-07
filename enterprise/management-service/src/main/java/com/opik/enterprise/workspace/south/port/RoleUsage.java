package com.opik.enterprise.workspace.south.port;

/**
 * How many use a role: {@code members} counts memberships (someone holding it in two workspaces counts twice),
 * {@code workspaces} the workspaces with at least one of them. Archived workspaces keep their members and count.
 */
public record RoleUsage(int members, int workspaces) {

    public static final RoleUsage NONE = new RoleUsage(0, 0);
}
