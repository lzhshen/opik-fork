package com.opik.enterprise.workspace.domain.serviceaccount;

import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRuleViolation.Rule;
import java.time.Instant;
import java.util.ArrayList;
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
        requireNewAccountRules(workspaceUsable, name, purpose);
        return new ServiceAccount(id, workspaceId, name.trim(), role, purpose.trim(),
                ServiceAccountStatus.PENDING_APPROVAL, requestedBy, now, List.of());
    }

    /**
     * {@code createServiceAccount}: a platform admin creates it, in effect at once (no approval), with its first key.
     *
     * @return the service account holding its first key, that key and its secret (handed out this once)
     * @throws ServiceAccountRuleViolation when the name or purpose is blank or the workspace is archived
     */
    public static IssuedKey createActive(String id, String workspaceId, boolean workspaceUsable, String name,
            ServiceAccountRole role, String purpose, String createdBy, Instant now, String firstKeyId) {
        requireNewAccountRules(workspaceUsable, name, purpose);
        return new ServiceAccount(id, workspaceId, name.trim(), role, purpose.trim(), ServiceAccountStatus.ACTIVE,
                createdBy, now, List.of()).issueKey(workspaceUsable, firstKeyId, now);
    }

    private static void requireNewAccountRules(boolean workspaceUsable, String name, String purpose) {
        if (!workspaceUsable) {
            throw new ServiceAccountRuleViolation(Rule.WORKSPACE_ARCHIVED);
        }
        if (isBlank(name)) {
            throw new ServiceAccountRuleViolation(Rule.NAME_REQUIRED);
        }
        if (isBlank(purpose)) {
            throw new ServiceAccountRuleViolation(Rule.PURPOSE_REQUIRED);
        }
    }

    /** Rebuilds a stored service account. */
    public static ServiceAccount of(String id, String workspaceId, String name, ServiceAccountRole role,
            String purpose, ServiceAccountStatus status, String requestedBy, Instant createdAt, List<ApiKey> keys) {
        return new ServiceAccount(id, workspaceId, name, role, purpose, status, requestedBy, createdAt, keys);
    }

    /**
     * {@code withdrawApplication}: only an application still waiting for approval can be withdrawn; the caller then
     * forgets it (the record is not kept).
     *
     * @throws ServiceAccountRuleViolation when it is already in effect
     */
    public void withdraw() {
        requirePending();
    }

    /**
     * {@code approveApplication}: a platform admin lets an application waiting for approval take effect, in a
     * workspace that is not archived. No key is issued; the requester creates keys afterwards. The comment is only
     * the reviewer's note, left with the approval and never needed.
     *
     * @return the service account now in effect
     * @throws ServiceAccountRuleViolation when it is already in effect or the workspace is archived
     */
    public ServiceAccount approve(boolean workspaceUsable, String comment) {
        requirePending();
        if (!workspaceUsable) {
            throw new ServiceAccountRuleViolation(Rule.WORKSPACE_ARCHIVED);
        }
        return new ServiceAccount(id, workspaceId, name, role, purpose, ServiceAccountStatus.ACTIVE, requestedBy,
                createdAt, keys);
    }

    /**
     * {@code rejectApplication}: a platform admin turns down an application waiting for approval; the caller then
     * forgets it (the record is not kept, open question Q3). The comment is only the reviewer's note.
     *
     * @throws ServiceAccountRuleViolation when it is already in effect
     */
    public void reject(String comment) {
        requirePending();
    }

    /**
     * {@code deleteServiceAccount}: only a service account in effect can be deleted; the caller then forgets it and
     * all its keys, so none of them is good for the next call. An application still waiting is withdrawn instead.
     *
     * @throws ServiceAccountRuleViolation while it waits for approval
     */
    public void delete() {
        if (status != ServiceAccountStatus.ACTIVE) {
            throw new ServiceAccountRuleViolation(Rule.NOT_ACTIVE);
        }
    }

    /**
     * {@code issueApiKey}: a key only for a service account in effect, in a workspace that is not archived. Only the
     * key's prefix and the digest of its secret are kept; the secret is handed out in the result, this once.
     *
     * @return the service account now holding the key, the key and its secret
     * @throws ServiceAccountRuleViolation while it waits for approval or when the workspace is archived
     */
    public IssuedKey issueKey(boolean workspaceUsable, String keyId, Instant now) {
        if (status != ServiceAccountStatus.ACTIVE) {
            throw new ServiceAccountRuleViolation(Rule.NOT_ACTIVE);
        }
        if (!workspaceUsable) {
            throw new ServiceAccountRuleViolation(Rule.WORKSPACE_ARCHIVED);
        }
        String secret = KeySecret.generate();
        ApiKey key = new ApiKey(keyId, KeySecret.prefixOf(secret), KeySecret.digestOf(secret), now, null);
        List<ApiKey> withKey = new ArrayList<>(keys);
        withKey.add(key);
        return new IssuedKey(new ServiceAccount(id, workspaceId, name, role, purpose, status, requestedBy, createdAt,
                withKey), key, secret);
    }

    /**
     * {@code revokeApiKey}: one of its keys is deleted; the others stay.
     *
     * @return the service account without the key, and the key that is gone
     * @throws ApiKeyNotFoundException when it has no key with this id
     */
    public RevokedKey revokeKey(String keyId) {
        ApiKey revoked = keys.stream().filter(key -> key.id().equals(keyId)).findFirst()
                .orElseThrow(() -> new ApiKeyNotFoundException(keyId));
        List<ApiKey> remaining = keys.stream().filter(key -> key != revoked).toList();
        return new RevokedKey(new ServiceAccount(id, workspaceId, name, role, purpose, status, requestedBy, createdAt,
                remaining), revoked);
    }

    /**
     * {@code owns}: which of its keys this secret is, matched by digest; empty when it is not one of them (made up or
     * deleted), or when the account is not in effect.
     */
    public Optional<ApiKey> keyFor(String secret) {
        if (status != ServiceAccountStatus.ACTIVE || secret == null) {
            return Optional.empty();
        }
        String digest = KeySecret.digestOf(secret);
        return keys.stream().filter(key -> key.secretHash().equals(digest)).findFirst();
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

    /** The account of the workspace manager who applied for it, or of the platform admin who created it. */
    public String requestedBy() {
        return requestedBy;
    }

    public Instant createdAt() {
        return createdAt;
    }

    /** Its keys, oldest first. */
    public List<ApiKey> keys() {
        return keys;
    }

    public int keyCount() {
        return keys.size();
    }

    /** When any of its keys was last used; empty when none ever was. */
    public Optional<Instant> lastUsedAt() {
        return keys.stream().map(ApiKey::lastUsed).flatMap(Optional::stream).max(Comparator.naturalOrder());
    }

    private void requirePending() {
        if (status != ServiceAccountStatus.PENDING_APPROVAL) {
            throw new ServiceAccountRuleViolation(Rule.NOT_PENDING);
        }
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
