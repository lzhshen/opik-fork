package com.opik.enterprise.workspace.south.port;

import com.opik.enterprise.workspace.domain.Subject;

/** Asks identity and sessions who a session token belongs to. */
public interface SessionResolver {

    /** The subject behind this token; unauthenticated when the token is missing or the session no longer counts. */
    Subject resolve(String sessionToken);
}
