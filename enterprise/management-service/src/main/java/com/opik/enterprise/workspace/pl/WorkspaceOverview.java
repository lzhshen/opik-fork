package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/**
 * What a member sees about a workspace on its overview ({@code getWorkspaceSummary}, US-OVW-01). The number of
 * projects lives in Opik and the page asks Opik for it.
 */
public record WorkspaceOverview(String name, Instant createdAt, int memberCount) {
}
