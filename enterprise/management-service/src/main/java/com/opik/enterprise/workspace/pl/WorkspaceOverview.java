package com.opik.enterprise.workspace.pl;

import java.time.Instant;
import java.util.List;

/**
 * What a member sees about a workspace on its overview ({@code getWorkspaceSummary}, US-OVW-01): when it was created,
 * how many members it has and whom to contact for more access. The number of projects lives in Opik and the page asks
 * Opik for it. {@code managers} is empty when nobody holds Manage there.
 */
public record WorkspaceOverview(String name, Instant createdAt, int memberCount, List<Manager> managers) {

    /** A manager of the workspace; name and department are null when nothing is known about them. */
    public record Manager(String account, String name, String department) {
    }
}
