package com.opik.enterprise.workspace.south.port;

import com.opik.enterprise.workspace.domain.serviceaccount.ApiKey;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccount;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Where service accounts and their keys are kept. */
public interface ServiceAccountRepository {

    /** The workspace's service accounts, oldest first (ties by name). */
    List<ServiceAccount> findByWorkspace(String workspaceId);

    /** Every service account of every workspace, those waiting for approval first, then oldest first. */
    List<ServiceAccount> findAll();

    /** The workspace's service account with this id; empty when it has none such. */
    Optional<ServiceAccount> findInWorkspace(String workspaceId, String id);

    /** How many service accounts are in effect in a workspace that is not archived. */
    int countActiveInUsableWorkspaces();

    /** How many requests wait for approval, in whichever workspace. */
    int countPendingApproval();

    /** The service account with this id, in whichever workspace; empty when there is none such. */
    Optional<ServiceAccount> findById(String id);

    /** The service account holding the key kept under this digest; empty when no key is (made up or deleted). */
    Optional<ServiceAccount> findByKeyDigest(String secretHash);

    /** Whether a service account of this workspace already has this name. */
    boolean nameTaken(String workspaceId, String name);

    /**
     * Stores a service account just applied for or created, with the keys it already holds.
     *
     * @throws ServiceAccountNameTakenException when another one in the workspace got the name first (the unique index)
     */
    void add(ServiceAccount serviceAccount);

    /**
     * Stores the new status of a service account already kept.
     *
     * @throws ServiceAccountNotFoundException when it is no longer kept (withdrawn meanwhile)
     */
    void saveStatus(ServiceAccount serviceAccount);

    /** Stores a key just issued to a service account already kept: its prefix and digest, never its secret. */
    void addKey(ServiceAccount serviceAccount, ApiKey key);

    /**
     * Records that a key was just used, only this one column and only when its last use is unknown or older than
     * {@code notAfter}: rewritten at most once a minute even though Opik calls back on every request.
     */
    void recordKeyUsed(String keyId, Instant usedAt, Instant notAfter);

    /** Forgets one key of a service account, keeping only its digest as deleted. */
    void removeKey(ServiceAccount serviceAccount, ApiKey key);

    /**
     * Forgets a service account and its keys (a withdrawn or rejected application is not kept), keeping only their
     * digests as deleted.
     */
    void remove(ServiceAccount serviceAccount);

    /** The name of the service account a key kept under this digest belonged to before it was deleted. */
    Optional<String> findDeletedKeyHolder(String secretHash);
}
