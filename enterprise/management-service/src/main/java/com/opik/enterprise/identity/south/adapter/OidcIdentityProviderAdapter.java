package com.opik.enterprise.identity.south.adapter;

import com.opik.enterprise.identity.south.port.Authentication;
import com.opik.enterprise.identity.south.port.IdentityProviderPort;
import java.net.URI;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.web.util.UriComponentsBuilder;

/** Identity source for dev/test environments: a standard OIDC provider, authorization-code flow (Q1). */
class OidcIdentityProviderAdapter implements IdentityProviderPort {

    private final IdentitySourceProperties.Oidc settings;

    OidcIdentityProviderAdapter(IdentitySourceProperties.Oidc settings) {
        this.settings = requireComplete(settings);
    }

    @Override
    public URI signInPage(String state, String accountHint) {
        UriComponentsBuilder page = UriComponentsBuilder.fromUriString(settings.authorizationUri())
                .queryParam("response_type", "code")
                .queryParam("client_id", settings.clientId())
                .queryParam("redirect_uri", settings.redirectUri())
                .queryParam("scope", settings.scope())
                .queryParam("state", state);
        if (accountHint != null && !accountHint.isBlank()) {
            page.queryParam("login_hint", accountHint);
        }
        return page.encode().build().toUri();
    }

    @Override
    public Authentication authenticate(Map<String, String> callbackParameters) {
        throw new UnsupportedOperationException("OIDC callback handling arrives with the first-sign-in slice");
    }

    private static IdentitySourceProperties.Oidc requireComplete(IdentitySourceProperties.Oidc settings) {
        if (settings == null || Stream.of(settings.authorizationUri(), settings.tokenUri(), settings.userinfoUri(),
                settings.clientId(), settings.clientSecret(), settings.redirectUri())
                .anyMatch(value -> value == null || value.isBlank())) {
            throw new IllegalStateException("Identity provider adapter 'oidc' needs enterprise.identity.oidc."
                    + "{authorization-uri, token-uri, userinfo-uri, client-id, client-secret, redirect-uri}");
        }
        return settings;
    }
}
