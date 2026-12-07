package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/**
 * One row of a workspace's member list: who, in which department, with which role and since when. {@code roleName} is
 * the role's English name ({@code Manage / Write / Annotate / Read} for the built-ins); the page translates built-ins.
 */
public record WorkspaceMember(String account, String name, String department, String roleId, String roleName,
        Instant joinedAt, boolean neverSignedIn) {
}
