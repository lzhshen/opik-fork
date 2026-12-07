package com.opik.enterprise.identity.south.adapter;

import com.opik.enterprise.identity.south.port.BuiltInAdminAuthenticator;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/** The built-in admin password comes from deployment configuration and is compared in constant time. */
@Component
@EnableConfigurationProperties(IdentitySourceProperties.class)
class ConfiguredBuiltInAdminAuthenticator implements BuiltInAdminAuthenticator {

    private final boolean enabled;
    private final byte[] password;

    ConfiguredBuiltInAdminAuthenticator(IdentitySourceProperties properties) {
        IdentitySourceProperties.BuiltInAdmin settings = properties.builtInAdmin();
        this.enabled = settings.enabled();
        if (enabled && (settings.password() == null || settings.password().isBlank())) {
            throw new IllegalStateException(
                    "The built-in admin account is enabled but enterprise.identity.built-in-admin.password is empty");
        }
        this.password = enabled ? settings.password().getBytes(StandardCharsets.UTF_8) : new byte[0];
    }

    @Override
    public boolean enabled() {
        return enabled;
    }

    @Override
    public boolean verify(String username, String password) {
        if (!enabled || username == null || password == null) {
            return false;
        }
        boolean passwordMatches = MessageDigest.isEqual(this.password, password.getBytes(StandardCharsets.UTF_8));
        return ACCOUNT.equals(username) & passwordMatches;
    }
}
