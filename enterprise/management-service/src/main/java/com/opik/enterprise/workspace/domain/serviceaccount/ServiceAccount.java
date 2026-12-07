package com.opik.enterprise.workspace.domain.serviceaccount;

import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRuleViolation.Rule;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * The service account aggregate: the identity an application uses to call Opik, belonging to one workspace (known by
 * id only) and to no employee. Its state only changes through its own methods, which check rules.md §4 themselves.
 */
public final class ServiceAccount {

    private final String id;
    private final String workspaceId;
    private final String name;
    private final ServiceAccountRole role;
    private final String purpose;
    private final ServiceAccountStatus status;
    private final String requestedBy;
    private final Instant createdAt;
    private final List<ApiKey> keys;

    private ServiceAccount(String id, String workspaceId, String name, ServiceAccountRole role, String purpose,
            ServiceAccountStatus status, String requestedBy, Instant createdAt, List<ApiKey> keys) {
        this.id = id;
        this.workspaceId = workspaceId;
        this.name = name;
        this.role = role;
        this.purpose = purpose;
        this.status = status;
        this.requestedBy = requestedBy;
        this.createdAt = createdAt;
        this.keys = List.copyOf(keys);
    }

    /**
     * {@code applyServiceAccount}: a workspace manager applies; the account waits for a platform admin, with no key.
     *
     * @throws ServiceAccountRuleViolation when the name or purpose is blank or the workspace is archived
     */
    public static ServiceAccount apply(String id, String workspaceId, boolean workspaceUsable, String name,
            ServiceAccountRole role, String purpose, String requestedBy, Instant now) {
        if (!workspaceUsable) {
            throw new ServiceAccountRuleViolation(Rule.WORKSPACE_ARCHIVED);
        }
        if (isBlank(name)) {
            throw new ServiceAccountRuleViolation(Rule.NAME_REQUIRED);
        }
        if (isBlank(purpose)) {
            throw new ServiceAccountRuleViolation(Rule.PURPOSE_REQUIRED);
        }
        return new ServiceAccount(id, workspaceId, name.trim(), role, purpose.trim(),
                ServiceAccountStatus.PENDING_APPROVAL, requestedBy, now, List.of());
    }

    /** Rebuilds a stored service account. */
    public static ServiceAccount of(String id, String workspaceId, String name, ServiceAccountRole role,
            String purpose, ServiceAccountStatus status, String requestedBy, Instant createdAt, List<ApiKey> keys) {
        return new ServiceAccount(id, workspaceId, name, role, purpose, status, requestedBy, createdAt, keys);
    }

    public String id() {
        return id;
    }

    public String workspaceId() {
        return workspaceId;
    }

    public String name() {
        return name;
    }

    public ServiceAccountRole role() {
        return role;
    }

    public String purpose() {
        return purpose;
    }

    public ServiceAccountStatus status() {
        return status;
    }

    /** The account of the workspace manager who applied for it. */
    public String requestedBy() {
        return requestedBy;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public int keyCount() {
        return keys.size();
    }

    /** When any of its keys was last used; empty when none ever was. */
    public Optional<Instant> lastUsedAt() {
        return keys.stream().map(ApiKey::lastUsed).flatMap(Optional::stream).max(Comparator.naturalOrder());
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
