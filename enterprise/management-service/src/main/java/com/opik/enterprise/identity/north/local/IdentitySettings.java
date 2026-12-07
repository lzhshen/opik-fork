package com.opik.enterprise.identity.north.local;

import java.util.List;

/**
 * The settings page's identity-source section (US-SET-01): which adapter is active, which ones exist, and whether the
 * built-in admin account is switched on. All of it is deployment configuration, shown read-only.
 */
public record IdentitySettings(String activeAdapter, List<Adapter> availableAdapters, boolean builtInAdminEnabled) {

    public record Adapter(String name, boolean implemented) {
    }
}
