package com.opik.enterprise.workspace.south.adapter;

import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.domain.Subject;
import com.opik.enterprise.workspace.south.port.SessionResolver;
import org.springframework.stereotype.Component;

@Component
class IdentitySessionResolver implements SessionResolver {

    private final IdentityAppService identity;

    IdentitySessionResolver(IdentityAppService identity) {
        this.identity = identity;
    }

    @Override
    public Subject resolve(String sessionToken) {
        return identity.resolveSession(sessionToken)
                .map(principal -> principal.platformAdmin()
                        ? Subject.platformAdmin(principal.account())
                        : Subject.employee(principal.account()))
                .orElse(Subject.unauthenticated());
    }
}
