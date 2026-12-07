package com.opik.enterprise.workspace.pl;

import java.time.Instant;
import java.util.List;

/**
 * What a platform admin sees when looking into one workspace from the admin console, archived ones included: its
 * managers, every member with role and join date, and every service account. The number of projects lives in Opik and
 * the page asks Opik for it. {@code archivedAt} is null while the workspace is in use.
 */
public record WorkspaceDetail(String name, String status, Instant createdAt, Instant archivedAt, int memberCount,
        int serviceAccountCount, List<WorkspaceMember> managers, List<WorkspaceMember> members,
        List<ServiceAccountItem> serviceAccounts) {
}
