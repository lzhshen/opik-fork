package com.opik.enterprise.workspace.south.port;

import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccount;
import java.util.List;

/** Where service accounts and their keys are kept. */
public interface ServiceAccountRepository {

    /** The workspace's service accounts, oldest first (ties by name). */
    List<ServiceAccount> findByWorkspace(String workspaceId);

    /** Whether a service account of this workspace already has this name. */
    boolean nameTaken(String workspaceId, String name);

    /**
     * Stores a service account just applied for or created.
     *
     * @throws ServiceAccountNameTakenException when another one in the workspace got the name first (the unique index)
     */
    void add(ServiceAccount serviceAccount);
}
