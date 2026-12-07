package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.workspace.north.local.Guarded;
import com.opik.enterprise.workspace.north.local.ServiceAccountAppService;
import com.opik.enterprise.workspace.pl.ServiceAccountItem;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Access management's service accounts (US-SA-01). */
@RestController
class ServiceAccountsController {

    private final ServiceAccountAppService serviceAccounts;

    ServiceAccountsController(ServiceAccountAppService serviceAccounts) {
        this.serviceAccounts = serviceAccounts;
    }

    @GetMapping("/enterprise-api/workspaces/{workspaceName}/service-accounts")
    ResponseEntity<List<ServiceAccountItem>> list(@PathVariable String workspaceName,
            @CookieValue(name = "sessionToken", required = false) String sessionToken) {
        return respond(serviceAccounts.listServiceAccounts(sessionToken, workspaceName), HttpStatus.OK);
    }

    @PostMapping("/enterprise-api/workspaces/{workspaceName}/service-accounts")
    ResponseEntity<ServiceAccountItem> apply(@PathVariable String workspaceName,
            @CookieValue(name = "sessionToken", required = false) String sessionToken,
            @RequestBody ApplyRequest request) {
        return respond(serviceAccounts.applyServiceAccount(sessionToken, workspaceName, request.name(),
                request.role(), request.purpose()), HttpStatus.CREATED);
    }

    private static <T> ResponseEntity<T> respond(Guarded<T> answer, HttpStatus allowed) {
        return switch (answer.outcome()) {
            case ALLOWED -> ResponseEntity.status(allowed).body(answer.value());
            case UNAUTHENTICATED -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            case FORBIDDEN -> ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        };
    }

    /** {@code role} is Read or Write (by English name or id); Read when left out. */
    record ApplyRequest(String name, String role, String purpose) {
    }
}
