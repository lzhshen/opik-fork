package com.opik.enterprise.workspace.pl;

import java.time.Instant;
import java.util.List;

/**
 * One row of the admin console's workspace list, with as many service accounts as its detail shows; the number of
 * projects lives in Opik and the page asks Opik for it.
 */
public record WorkspaceSummary(String name, String status, List<Manager> managers, int memberCount,
        int serviceAccountCount, Instant createdAt) {

    /** A manager of the workspace, by account and name. */
    public record Manager(String account, String name) {
    }
}
