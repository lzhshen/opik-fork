package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.shared.Operator;
import com.opik.enterprise.shared.PlatformAdminOnly;
import com.opik.enterprise.workspace.domain.role.BuiltInRoleImmutableException;
import com.opik.enterprise.workspace.domain.role.InvalidBaseRoleException;
import com.opik.enterprise.workspace.domain.role.InvalidRoleNameException;
import com.opik.enterprise.workspace.domain.role.PermissionNotAdjustableException;
import com.opik.enterprise.workspace.domain.role.RoleInUseException;
import com.opik.enterprise.workspace.domain.role.UnknownRoleException;
import com.opik.enterprise.workspace.north.local.RoleAppService;
import com.opik.enterprise.workspace.pl.NewCustomRole;
import com.opik.enterprise.workspace.pl.RoleCatalog;
import com.opik.enterprise.workspace.pl.RoleCatalog.RoleSummary;
import com.opik.enterprise.workspace.domain.role.RoleNameTakenException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The admin console's roles and permission matrix (US-ROLE-01) and creating custom roles (US-ROLE-02). Changing or
 * deleting a role (US-ROLE-03) is answered here too, so a direct request against a built-in role is refused by the
 * service, not only hidden on the page. Platform admins only.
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

    @PostMapping("/enterprise-api/roles")
    @ResponseStatus(HttpStatus.CREATED)
    RoleSummary create(@RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator,
            @RequestBody NewCustomRole draft) {
        return roles.createCustomRole(operator.account(), draft);
    }

    @PutMapping("/enterprise-api/roles/{roleId}")
    RoleSummary revise(@RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator, @PathVariable String roleId,
            @RequestBody NewCustomRole draft) {
        return roles.reviseCustomRole(operator.account(), roleId, draft);
    }

    @DeleteMapping("/enterprise-api/roles/{roleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator, @PathVariable String roleId) {
        roles.deleteCustomRole(operator.account(), roleId);
    }

    @ExceptionHandler(BuiltInRoleImmutableException.class)
    ResponseEntity<ErrorResponse> builtInRoleImmutable() {
        return refuse(HttpStatus.CONFLICT, "BUILT_IN_ROLE_IMMUTABLE", "Default roles cannot be changed or deleted");
    }

    @ExceptionHandler(InvalidRoleNameException.class)
    ResponseEntity<ErrorResponse> invalidRoleName(InvalidRoleNameException e) {
        return e.reason() == InvalidRoleNameException.Reason.REQUIRED
                ? refuse(HttpStatus.BAD_REQUEST, "ROLE_NAME_REQUIRED", "Enter a role name")
                : refuse(HttpStatus.BAD_REQUEST, "ROLE_NAME_TOO_LONG", "A role name is at most 64 characters");
    }

    @ExceptionHandler(InvalidBaseRoleException.class)
    ResponseEntity<ErrorResponse> invalidBaseRole() {
        return refuse(HttpStatus.BAD_REQUEST, "INVALID_BASE_ROLE", "A custom role starts from Write, Annotate or Read");
    }

    @ExceptionHandler(PermissionNotAdjustableException.class)
    ResponseEntity<ErrorResponse> permissionNotAdjustable() {
        return refuse(HttpStatus.BAD_REQUEST, "PERMISSION_NOT_ADJUSTABLE",
                "Workspace management permissions belong to Manage only and cannot be added to a custom role");
    }

    @ExceptionHandler(RoleNameTakenException.class)
    ResponseEntity<ErrorResponse> roleNameTaken() {
        return refuse(HttpStatus.CONFLICT, "ROLE_NAME_TAKEN", "A role with this name already exists");
    }

    @ExceptionHandler(RoleInUseException.class)
    ResponseEntity<RoleInUseResponse> roleInUse(RoleInUseException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new RoleInUseResponse("ROLE_IN_USE",
                "Members use this role. Reassign them first", e.membersUsing()));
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

    /** {@code memberCount} memberships still hold the role, for the page's "reassign them first" message. */
    record RoleInUseResponse(String code, String message, long memberCount) {
    }
}
