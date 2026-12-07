package com.opik.enterprise.identity.north.remote;

import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.pl.UserCounts;
import com.opik.enterprise.shared.PlatformAdminOnly;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The admin console's users: the overview's numbers (US-ADM-01). Platform admins only. */
@RestController
@PlatformAdminOnly
class UsersController {

    private final IdentityAppService identity;

    UsersController(IdentityAppService identity) {
        this.identity = identity;
    }

    @GetMapping("/enterprise-api/users/summary")
    UserCounts summary() {
        return identity.getUserSummary();
    }
}
