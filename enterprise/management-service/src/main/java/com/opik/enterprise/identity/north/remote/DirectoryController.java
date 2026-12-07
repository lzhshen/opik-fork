package com.opik.enterprise.identity.north.remote;

import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.south.port.EmployeeProfile;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** {@code searchDirectory}: signed-in people search the employee directory. */
@RestController
class DirectoryController {

    private final IdentityAppService identity;

    DirectoryController(IdentityAppService identity) {
        this.identity = identity;
    }

    @GetMapping("/enterprise-api/directory/employees")
    ResponseEntity<List<EmployeeResponse>> search(@RequestParam(name = "q", defaultValue = "") String keyword,
            @CookieValue(name = SessionCookies.SESSION_COOKIE, required = false) String sessionToken) {
        if (identity.whoAmI(sessionToken).isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(identity.searchDirectory(keyword).stream().map(EmployeeResponse::of).toList());
    }

    record EmployeeResponse(String account, String name, String department) {

        static EmployeeResponse of(EmployeeProfile employee) {
            return new EmployeeResponse(employee.account(), employee.name(), employee.department());
        }
    }
}
