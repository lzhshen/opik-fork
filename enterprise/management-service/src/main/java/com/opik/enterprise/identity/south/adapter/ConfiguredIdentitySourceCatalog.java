package com.opik.enterprise.identity.south.adapter;

import com.opik.enterprise.identity.south.port.IdentitySourceCatalog;
import java.util.List;
import java.util.Locale;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Reads the identity source from {@code enterprise.identity.provider}. The adapters on offer follow the settings page of
 * the PRD (US-SET-01): oidc for dev/test, local, and uass, which is built when deploying inside the company (Q1).
 */
@Component
@EnableConfigurationProperties(IdentitySourceProperties.class)
class ConfiguredIdentitySourceCatalog implements IdentitySourceCatalog {

    private static final List<Adapter> AVAILABLE = List.of(
            new Adapter("oidc", true),
            new Adapter("local", true),
            new Adapter("uass", false));

    private final String activeAdapter;

    ConfiguredIdentitySourceCatalog(IdentitySourceProperties properties) {
        this.activeAdapter = properties.provider() == null
                ? null
                : properties.provider().name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String activeAdapter() {
        return activeAdapter;
    }

    @Override
    public List<Adapter> availableAdapters() {
        return AVAILABLE;
    }
}
