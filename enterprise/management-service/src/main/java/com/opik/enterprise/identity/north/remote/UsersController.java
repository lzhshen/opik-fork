package com.opik.enterprise.identity.north.remote;

import com.opik.enterprise.identity.domain.user.BuiltInAdminImmutableException;
import com.opik.enterprise.identity.domain.user.CannotChangeOwnPlatformRoleException;
import com.opik.enterprise.identity.domain.user.LastPlatformAdminException;
import com.opik.enterprise.identity.domain.user.PlatformRole;
import com.opik.enterprise.identity.domain.user.UserStatusChangeRefusedException;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.north.local.UserNotFoundException;
import com.opik.enterprise.identity.north.local.UserSummary;
import com.opik.enterprise.identity.pl.UserCounts;
import com.opik.enterprise.shared.Operator;
import com.opik.enterprise.shared.PlatformAdminOnly;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The admin console's users: everyone who ever signed in except the built-in admin account (US-USR-01), and the
 * overview's numbers (US-ADM-01), granting or taking back platform admin (US-USR-02), and deactivating and
 * reactivating people (US-USR-03). Platform admins only. How many workspaces each person is in comes from the workspace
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
    ResponseEntity<?> changePlatformRole(@PathVariable String account,
            @RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator,
            @RequestBody ChangePlatformRoleRequest request) {
        if (request.platformRole() == null) {
            return invalidPlatformRole();
        }
        return ResponseEntity.ok(identity.changePlatformRole(operator.account(), account, request.platformRole()));
    }

    /** US-USR-03: deactivate someone; their sessions end at once. */
    @PostMapping("/enterprise-api/users/{account}/deactivate")
    UserSummary deactivate(@PathVariable String account,
            @RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator) {
        return identity.deactivateUser(operator.account(), account);
    }

    /** US-USR-03: let a deactivated person sign in again. */
    @PostMapping("/enterprise-api/users/{account}/reactivate")
    UserSummary reactivate(@PathVariable String account,
            @RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator) {
        return identity.reactivateUser(operator.account(), account);
    }

    /** The body names no platform role, or one that does not exist. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ErrorResponse> invalidPlatformRole() {
        return refuse(HttpStatus.BAD_REQUEST, "INVALID_PLATFORM_ROLE", "The platform role is PLATFORM_ADMIN or MEMBER");
    }

    @ExceptionHandler(UserNotFoundException.class)
    ResponseEntity<ErrorResponse> userNotFound() {
        return refuse(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Nobody has signed in under this account");
    }

    /** The built-in admin account stays a platform admin (rule 5). */
    @ExceptionHandler(BuiltInAdminImmutableException.class)
    ResponseEntity<ErrorResponse> builtInAdminImmutable() {
        return refuse(HttpStatus.BAD_REQUEST, "BUILT_IN_ADMIN_IMMUTABLE", "The built-in admin account cannot be changed");
    }

    /** Nobody changes their own platform role; another admin must (rule 1). */
    @ExceptionHandler(CannotChangeOwnPlatformRoleException.class)
    ResponseEntity<ErrorResponse> cannotModifySelf() {
        return refuse(HttpStatus.BAD_REQUEST, "CANNOT_MODIFY_SELF", "Another admin must change your platform role");
    }

    /** Taking it back from the last active employee platform admin; the built-in admin does not count (rule 1). */
    @ExceptionHandler(LastPlatformAdminException.class)
    ResponseEntity<ErrorResponse> lastPlatformAdmin() {
        return refuse(HttpStatus.CONFLICT, "LAST_PLATFORM_ADMIN",
                "At least one employee must remain a platform admin");
    }

    /** Rule 5: not oneself, not the last active employee platform admin, never the built-in admin. */
    @ExceptionHandler(UserStatusChangeRefusedException.class)
    ResponseEntity<ErrorResponse> refused(UserStatusChangeRefusedException refused) {
        return switch (refused.reason()) {
            case SELF -> refuse(HttpStatus.BAD_REQUEST, "CANNOT_DEACTIVATE_SELF", "You cannot deactivate yourself");
            case LAST_PLATFORM_ADMIN -> refuse(HttpStatus.CONFLICT, "LAST_PLATFORM_ADMIN",
                    "At least one active platform admin must remain");
            case BUILT_IN -> refuse(HttpStatus.BAD_REQUEST, "BUILT_IN_ADMIN",
                    "The built-in admin account cannot be changed");
        };
    }

    private static ResponseEntity<ErrorResponse> refuse(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(code, message));
    }

    /** {@code code} tells the page which message to show in the person's language. */
    record ErrorResponse(String code, String message) {
    }

    /** The person now holds {@code platformRole}. */
    record ChangePlatformRoleRequest(PlatformRole platformRole) {
    }
}
