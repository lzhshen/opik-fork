package com.opik.enterprise.identity.south.port;

import java.util.List;

/**
 * What the deployment configured as identity source (CAP-IDP), for the settings page to show read-only (US-SET-01).
 */
public interface IdentitySourceCatalog {

    /** The adapter that authenticates employees, e.g. {@code oidc}. */
    String activeAdapter();

    /** The adapters a deployment can choose from; an unimplemented one is listed but cannot be selected yet. */
    List<Adapter> availableAdapters();

    record Adapter(String name, boolean implemented) {
    }
}
