package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.shared.PlatformAdminOnly;
import com.opik.enterprise.workspace.north.local.RoleAppService;
import com.opik.enterprise.workspace.pl.RoleCatalog;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The admin console's roles and permission matrix (US-ROLE-01). Platform admins only. */
@RestController
@PlatformAdminOnly
class RolesController {

    private final RoleAppService roles;

    RolesController(RoleAppService roles) {
        this.roles = roles;
    }

    @GetMapping("/enterprise-api/roles")
    RoleCatalog list() {
        return roles.listRoles();
    }
}
