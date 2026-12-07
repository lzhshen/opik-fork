package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.shared.PlatformAdminOnly;
import com.opik.enterprise.workspace.domain.role.BuiltInRoleImmutableException;
import com.opik.enterprise.workspace.domain.role.UnknownRoleException;
import com.opik.enterprise.workspace.north.local.RoleAppService;
import com.opik.enterprise.workspace.pl.RoleCatalog;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The admin console's roles and permission matrix (US-ROLE-01). Changing or deleting a role is answered here so that
 * a direct request against a built-in role is refused by the service, not only hidden on the page; custom roles
 * arrive with US-ROLE-02/03. Platform admins only.
 */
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

    @PutMapping("/enterprise-api/roles/{roleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revise(@PathVariable String roleId) {
        roles.reviseRole(roleId);
    }

    @DeleteMapping("/enterprise-api/roles/{roleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String roleId) {
        roles.deleteRole(roleId);
    }

    @ExceptionHandler(BuiltInRoleImmutableException.class)
    ResponseEntity<ErrorResponse> builtInRoleImmutable() {
        return refuse(HttpStatus.CONFLICT, "BUILT_IN_ROLE_IMMUTABLE", "Default roles cannot be changed or deleted");
    }

    @ExceptionHandler(UnknownRoleException.class)
    ResponseEntity<ErrorResponse> roleNotFound() {
        return refuse(HttpStatus.NOT_FOUND, "ROLE_NOT_FOUND", "There is no role with this id");
    }

    private static ResponseEntity<ErrorResponse> refuse(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(code, message));
    }

    /** {@code code} tells the page which message to show in the person's language. */
    record ErrorResponse(String code, String message) {
    }
}
