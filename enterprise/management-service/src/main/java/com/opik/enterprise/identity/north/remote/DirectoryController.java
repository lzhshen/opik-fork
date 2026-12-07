package com.opik.enterprise.identity.north.remote;

import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.south.port.DirectoryUnavailableException;
import com.opik.enterprise.identity.south.port.EmployeeProfile;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code searchDirectory}: signed-in people search the employee directory; {@code excludePlatformAdmins=true} when
 * picking someone to put into a workspace.
 */
@RestController
class DirectoryController {

    private final IdentityAppService identity;

    DirectoryController(IdentityAppService identity) {
        this.identity = identity;
    }

    @GetMapping("/enterprise-api/directory/employees")
    ResponseEntity<List<EmployeeResponse>> search(@RequestParam(name = "q", defaultValue = "") String keyword,
            @RequestParam(name = "excludePlatformAdmins", defaultValue = "false") boolean excludePlatformAdmins,
            @CookieValue(name = SessionCookies.SESSION_COOKIE, required = false) String sessionToken) {
        if (identity.whoAmI(sessionToken).isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        List<EmployeeProfile> found = excludePlatformAdmins
                ? identity.searchDirectoryExcludingPlatformAdmins(keyword)
                : identity.searchDirectory(keyword);
        return ResponseEntity.ok(found.stream().map(EmployeeResponse::of).toList());
    }

    /** Unavailable is its own answer, so the page says "directory temporarily unavailable", not "nobody found". */
    @ExceptionHandler(DirectoryUnavailableException.class)
    ResponseEntity<ErrorResponse> directoryUnavailable() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ErrorResponse("DIRECTORY_UNAVAILABLE", "The employee directory is temporarily unavailable"));
    }

    record ErrorResponse(String code, String message) {
    }

    record EmployeeResponse(String account, String name, String department) {

        static EmployeeResponse of(EmployeeProfile employee) {
            return new EmployeeResponse(employee.account(), employee.name(), employee.department());
        }
    }
}
