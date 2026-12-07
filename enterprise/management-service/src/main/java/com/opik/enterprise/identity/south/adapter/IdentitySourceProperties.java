package com.opik.enterprise.identity.south.adapter;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Deployment configuration of the identity source: which adapter authenticates employees. */
@ConfigurationProperties("enterprise.identity")
public record IdentitySourceProperties(IdentityProviderKind provider) {
}
