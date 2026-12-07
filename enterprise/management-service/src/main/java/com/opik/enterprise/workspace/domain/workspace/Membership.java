package com.opik.enterprise.workspace.domain.workspace;

import java.time.Instant;

/** One person's membership in a workspace: the account, the id of the one role they hold there, and since when. */
public record Membership(String account, String roleId, Instant joinedAt) {
}
