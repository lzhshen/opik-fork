package com.opik.enterprise.identity.south.adapter;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Deployment configuration of the identity source.
 *
 * @param provider which adapter authenticates employees
 * @param oidc     settings of the {@code oidc} adapter; required only when it is selected
 */
@ConfigurationProperties("enterprise.identity")
public record IdentitySourceProperties(IdentityProviderKind provider, Oidc oidc) {

    /**
     * A standard OpenID Connect provider (authorization-code flow). Claims are read from the userinfo endpoint.
     */
    public record Oidc(
            String authorizationUri,
            String tokenUri,
            String userinfoUri,
            String clientId,
            String clientSecret,
            String redirectUri,
            @DefaultValue("openid profile") String scope,
            @DefaultValue("preferred_username") String accountClaim,
            @DefaultValue("name") String nameClaim,
            @DefaultValue("department") String departmentClaim,
            @DefaultValue("5s") Duration timeout) {
    }
}
