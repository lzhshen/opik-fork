package com.opik.enterprise.workspace.south.port;

import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccount;
import java.util.List;

/** Where service accounts and their keys are kept. */
public interface ServiceAccountRepository {

    /** The workspace's service accounts, oldest first (ties by name). */
    List<ServiceAccount> findByWorkspace(String workspaceId);

    /** Stores a service account just applied for or created. */
    void add(ServiceAccount serviceAccount);
}
