package com.opik.enterprise.workspace.pl;

import java.util.List;

/**
 * The admin console overview's workspace numbers ({@code getWorkspaceSummary}): how many are in use and archived, and
 * the names of those in use that have no manager, oldest first (rule 2).
 */
public record WorkspaceCounts(int activeCount, int archivedCount, List<String> workspacesWithoutManager) {
}
