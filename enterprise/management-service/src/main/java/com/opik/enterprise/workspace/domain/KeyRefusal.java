package com.opik.enterprise.workspace.domain;

import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccount;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import java.util.Optional;

/** Why a service account key was refused, as the audit trail tells it (rules.md §7, "API Key 请求被拒绝"). */
public enum KeyRefusal {
    /** Nobody ever held it, or it was not sent at all. */
    INVALID_KEY,
    /** It belonged to a service account, but was deleted, alone or with the service account. */
    DELETED_KEY,
    NO_WORKSPACE_ACCESS,
    WORKSPACE_ARCHIVED,
    MISSING_PERMISSION;

    /** Why a key held by a service account in effect was refused in the workspace asked for. */
    public static KeyRefusal of(ServiceAccount holder, Optional<Workspace> workspace) {
        if (workspace.isEmpty() || !workspace.get().id().equals(holder.workspaceId())) {
            return NO_WORKSPACE_ACCESS;
        }
        return workspace.get().isUsable() ? MISSING_PERMISSION : WORKSPACE_ARCHIVED;
    }
}
