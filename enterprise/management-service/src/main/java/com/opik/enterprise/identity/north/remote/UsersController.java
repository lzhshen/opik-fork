package com.opik.enterprise.identity.north.remote;

import com.opik.enterprise.identity.domain.user.PlatformRole;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.north.local.UserSummary;
import com.opik.enterprise.identity.pl.UserCounts;
import com.opik.enterprise.shared.Operator;
import com.opik.enterprise.shared.PlatformAdminOnly;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The admin console's users: everyone who ever signed in except the built-in admin account (US-USR-01), and the
 * overview's numbers (US-ADM-01), and granting or taking back platform admin (US-USR-02). Platform admins only. How many workspaces each person is in comes from the workspace
 * module; the page puts the two together.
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

    @GetMapping("/enterprise-api/users/summary")
    UserCounts summary() {
        return identity.getUserSummary();
    }

    @PutMapping("/enterprise-api/users/{account}/platform-role")
    UserSummary changePlatformRole(@PathVariable String account,
            @RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator,
            @RequestBody ChangePlatformRoleRequest request) {
        return identity.changePlatformRole(operator.account(), account, request.platformRole());
    }

    /** The person now holds {@code platformRole}. */
    record ChangePlatformRoleRequest(PlatformRole platformRole) {
    }
}
