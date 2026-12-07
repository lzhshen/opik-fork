package com.opik.enterprise.identity.south.port;

import java.net.URI;
import java.util.Map;

/**
 * Authenticates an employee against the configured identity source (CAP-IDP). The browser is sent to
 * {@link #signInPage}; the source sends it back to our callback, whose query parameters go to {@link #authenticate}.
 * Protocol details (OIDC codes, tokens, UASS tickets) stay inside the adapters.
 */
public interface IdentityProviderPort {

    /** Where to send the browser to sign in. {@code state} must come back on the callback unchanged. */
    URI signInPage(String state, String accountHint);

    /** Verifies what the identity source sent back and answers who signed in, or why not. */
    Authentication authenticate(Map<String, String> callbackParameters);
}
