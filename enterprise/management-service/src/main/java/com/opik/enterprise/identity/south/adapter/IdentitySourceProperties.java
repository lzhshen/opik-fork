package com.opik.enterprise.identity.south.adapter;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Deployment configuration of the identity source.
 *
 * @param provider which adapter authenticates employees
 * @param oidc         settings of the {@code oidc} adapter; required only when it is selected
 * @param builtInAdmin the emergency {@code admin} account; off unless switched on (Q5)
 */
@ConfigurationProperties("enterprise.identity")
public record IdentitySourceProperties(IdentityProviderKind provider, Oidc oidc, BuiltInAdmin builtInAdmin) {

    public IdentitySourceProperties {
        builtInAdmin = builtInAdmin == null ? new BuiltInAdmin(false, null) : builtInAdmin;
    }

    /** The built-in admin account {@code admin}; the password comes from deployment configuration. */
    public record BuiltInAdmin(@DefaultValue("false") boolean enabled, String password) {

        @Override
        public String toString() {
            return "BuiltInAdmin[enabled=" + enabled + ", password=***]";
        }
    }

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
