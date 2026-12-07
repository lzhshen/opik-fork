package com.opik.enterprise.workspace.domain.workspace;

/** One person's membership in a workspace: the account and the id of the one role they hold there. */
public record Membership(String account, String roleId) {
}
