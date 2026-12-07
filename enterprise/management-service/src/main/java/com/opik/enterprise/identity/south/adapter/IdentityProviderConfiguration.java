package com.opik.enterprise.identity.south.adapter;

import com.opik.enterprise.identity.south.port.IdentityProviderPort;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Picks the identity-source adapter named by {@code enterprise.identity.provider}. A selected adapter that has no
 * implementation stops the service at startup instead of failing on the first sign-in (CAP-IDP, Q1).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(IdentitySourceProperties.class)
public class IdentityProviderConfiguration {

    @Bean
    IdentityProviderPort identityProvider(IdentitySourceProperties properties) {
        IdentityProviderKind kind = properties.provider();
        if (kind == null) {
            throw new IllegalStateException("enterprise.identity.provider is not configured (oidc | stub | uass)");
        }
        return switch (kind) {
            case STUB -> new StubIdentityProviderAdapter();
            case OIDC -> throw new IllegalStateException("oidc adapter is not wired yet");
            case UASS -> throw new IllegalStateException(
                    "Identity provider adapter 'uass' is not implemented yet; configure enterprise.identity.provider"
                            + " as 'oidc' or 'stub' until the UASS adapter ships");
        };
    }
}
