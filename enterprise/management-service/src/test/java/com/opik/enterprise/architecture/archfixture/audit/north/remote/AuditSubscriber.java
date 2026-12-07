package com.opik.enterprise.architecture.archfixture.audit.north.remote;

import com.opik.enterprise.architecture.archfixture.identity.pl.SignedIn;
import com.opik.enterprise.architecture.archfixture.workspace.pl.WorkspaceCreated;

public class AuditSubscriber {
    void on(SignedIn event) {
    }

    void on(WorkspaceCreated event) {
    }
}
