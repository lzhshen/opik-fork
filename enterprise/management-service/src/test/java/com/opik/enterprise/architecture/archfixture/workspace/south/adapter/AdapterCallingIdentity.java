package com.opik.enterprise.architecture.archfixture.workspace.south.adapter;

import com.opik.enterprise.architecture.archfixture.identity.north.local.IdentityAppService;
import com.opik.enterprise.architecture.archfixture.identity.pl.SignedIn;

public class AdapterCallingIdentity {
    IdentityAppService identity;
    SignedIn event;
}
