package com.opik.enterprise.identity.north.remote;

import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.north.local.UserSummary;
import com.opik.enterprise.shared.PlatformAdminOnly;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The admin console's users (US-USR-01): everyone who ever signed in, except the built-in admin account. Platform
 * admins only. How many workspaces each person is in comes from the workspace module; the page puts the two together.
 */
@RestController
@PlatformAdminOnly
class UsersController {

    private final IdentityAppService identity;

    UsersController(IdentityAppService identity) {
        this.identity = identity;
    }

    @GetMapping("/enterprise-api/users")
    List<UserSummary> list(@RequestParam(name = "q", defaultValue = "") String keyword) {
        return identity.listUsers(keyword);
    }
}
