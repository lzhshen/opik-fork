package com.opik.enterprise.identity.north.remote;

import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.north.local.IdentitySettings;
import com.opik.enterprise.shared.PlatformAdminOnly;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The settings page's identity source (US-SET-01). Platform admins only, and read-only: the identity source is chosen at
 * deployment time, so there is deliberately no endpoint to change it.
 */
@RestController
@PlatformAdminOnly
class IdentitySettingsController {

    private final IdentityAppService identity;

    IdentitySettingsController(IdentityAppService identity) {
        this.identity = identity;
    }

    @GetMapping("/enterprise-api/settings/identity")
    IdentitySettings identitySettings() {
        return identity.getIdentitySettings();
    }
}
