package com.opik.enterprise.identity.south.adapter;

/** The identity-source adapters a deployment can select. {@code UASS} is reserved for production (Q1). */
public enum IdentityProviderKind {
    OIDC, STUB, UASS
}
