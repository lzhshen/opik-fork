package com.opik.enterprise.workspace.pl;

import java.time.Instant;
import java.util.List;

/**
 * One row of the admin console's workspace list. There are no service accounts yet (US-SA-*), so their count is 0;
 * the number of projects lives in Opik and the page asks Opik for it.
 */
public record WorkspaceSummary(String name, String status, List<Manager> managers, int memberCount,
        int serviceAccountCount, Instant createdAt) {

    /** A manager of the workspace, by account and name. */
    public record Manager(String account, String name) {
    }
}
