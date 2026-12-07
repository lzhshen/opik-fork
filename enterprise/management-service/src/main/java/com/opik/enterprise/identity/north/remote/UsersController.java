package com.opik.enterprise.identity.north.remote;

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
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The admin console's users: everyone who ever signed in except the built-in admin account (US-USR-01), and the
 * overview's numbers (US-ADM-01), deactivating and reactivating people (US-USR-03). Platform admins only. How many workspaces each person is in comes from the workspace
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

    @ExceptionHandler(UserNotFoundException.class)
    ResponseEntity<ErrorResponse> notFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse("USER_NOT_FOUND", "No one with this account has signed in"));
    }

    /** Rule 5: not oneself, not the last active employee platform admin, never the built-in admin. */
    @ExceptionHandler(UserStatusChangeRefusedException.class)
    ResponseEntity<ErrorResponse> refused(UserStatusChangeRefusedException refused) {
        return switch (refused.reason()) {
            case SELF -> ResponseEntity.badRequest()
                    .body(new ErrorResponse("CANNOT_DEACTIVATE_SELF", "You cannot deactivate yourself"));
            case LAST_PLATFORM_ADMIN -> ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(new ErrorResponse("LAST_PLATFORM_ADMIN",
                            "At least one active platform admin must remain"));
            case BUILT_IN -> ResponseEntity.badRequest()
                    .body(new ErrorResponse("BUILT_IN_ADMIN", "The built-in admin account cannot be changed"));
        };
    }

    record ErrorResponse(String code, String message) {
    }
}
