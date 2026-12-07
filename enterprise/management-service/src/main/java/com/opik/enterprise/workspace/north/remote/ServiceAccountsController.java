package com.opik.enterprise.workspace.north.remote;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.opik.enterprise.shared.Operator;
import com.opik.enterprise.shared.PlatformAdminOnly;
import com.opik.enterprise.workspace.domain.serviceaccount.ApiKeyNotFoundException;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRuleViolation;
import com.opik.enterprise.workspace.north.local.Guarded;
import com.opik.enterprise.workspace.north.local.ServiceAccountAppService;
import com.opik.enterprise.workspace.pl.ApiKeyItem;
import com.opik.enterprise.workspace.pl.IssuedApiKey;
import com.opik.enterprise.workspace.pl.NewServiceAccount;
import com.opik.enterprise.workspace.pl.ServiceAccountCounts;
import com.opik.enterprise.workspace.pl.ServiceAccountItem;
import com.opik.enterprise.workspace.south.port.ServiceAccountNameTakenException;
import com.opik.enterprise.workspace.south.port.ServiceAccountNotFoundException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Access management's service accounts and their keys (US-SA-01, US-SA-03, US-SA-05), and the admin console's list,
 * review and deletion.
 */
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

    /**
     * A manager's application (waiting for approval) or a platform admin's service account (in effect, with
     * {@code initialKey} answered this once); the same fields as a list row either way.
     */
    @PostMapping("/enterprise-api/workspaces/{workspaceName}/service-accounts")
    ResponseEntity<NewServiceAccountResponse> add(@PathVariable String workspaceName,
            @CookieValue(name = "sessionToken", required = false) String sessionToken,
            @RequestBody ApplyRequest request) {
        Guarded<NewServiceAccount> added = serviceAccounts.addServiceAccount(sessionToken, workspaceName,
                request.name(), request.role(), request.purpose());
        return respond(added.map(NewServiceAccountResponse::of), HttpStatus.CREATED);
    }

    @DeleteMapping("/enterprise-api/workspaces/{workspaceName}/service-accounts/{id}")
    ResponseEntity<Void> withdraw(@PathVariable String workspaceName, @PathVariable String id,
            @CookieValue(name = "sessionToken", required = false) String sessionToken) {
        return respond(serviceAccounts.withdrawApplication(sessionToken, workspaceName, id), HttpStatus.NO_CONTENT);
    }

    /** Deletes a service account in effect; an application still waiting is withdrawn with {@code DELETE} instead. */
    @PostMapping("/enterprise-api/workspaces/{workspaceName}/service-accounts/{id}/delete")
    ResponseEntity<Void> delete(@PathVariable String workspaceName, @PathVariable String id,
            @CookieValue(name = "sessionToken", required = false) String sessionToken) {
        return respond(serviceAccounts.deleteServiceAccount(sessionToken, workspaceName, id), HttpStatus.NO_CONTENT);
    }

    @GetMapping("/enterprise-api/workspaces/{workspaceName}/service-accounts/{id}/keys")
    ResponseEntity<List<ApiKeyItem>> listKeys(@PathVariable String workspaceName, @PathVariable String id,
            @CookieValue(name = "sessionToken", required = false) String sessionToken) {
        return respond(serviceAccounts.listApiKeys(sessionToken, workspaceName, id), HttpStatus.OK);
    }

    /** The new key's full secret is in this answer only; it can never be fetched again. */
    @PostMapping("/enterprise-api/workspaces/{workspaceName}/service-accounts/{id}/keys")
    ResponseEntity<IssuedApiKey> issueKey(@PathVariable String workspaceName, @PathVariable String id,
            @CookieValue(name = "sessionToken", required = false) String sessionToken) {
        return respond(serviceAccounts.issueApiKey(sessionToken, workspaceName, id), HttpStatus.CREATED);
    }

    @DeleteMapping("/enterprise-api/workspaces/{workspaceName}/service-accounts/{id}/keys/{keyId}")
    ResponseEntity<Void> revokeKey(@PathVariable String workspaceName, @PathVariable String id,
            @PathVariable String keyId, @CookieValue(name = "sessionToken", required = false) String sessionToken) {
        return respond(serviceAccounts.revokeApiKey(sessionToken, workspaceName, id, keyId), HttpStatus.NO_CONTENT);
    }

    @GetMapping("/enterprise-api/service-accounts")
    @PlatformAdminOnly
    List<ServiceAccountItem> listAll() {
        return serviceAccounts.listAllServiceAccounts();
    }

    /** The admin console overview's service accounts card and its "waiting for approval" to-do (US-ADM-01). */
    @GetMapping("/enterprise-api/service-accounts/summary")
    @PlatformAdminOnly
    ServiceAccountCounts summary() {
        return serviceAccounts.getServiceAccountSummary();
    }

    @PostMapping("/enterprise-api/service-accounts/{id}/approve")
    @PlatformAdminOnly
    ServiceAccountItem approve(@RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator,
            @PathVariable String id, @RequestBody(required = false) ReviewRequest request) {
        return serviceAccounts.approveApplication(operator.account(), id, commentOf(request));
    }

    @PostMapping("/enterprise-api/service-accounts/{id}/reject")
    @PlatformAdminOnly
    ResponseEntity<Void> reject(@RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator,
            @PathVariable String id, @RequestBody(required = false) ReviewRequest request) {
        serviceAccounts.rejectApplication(operator.account(), id, commentOf(request));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/enterprise-api/service-accounts/{id}/delete")
    @PlatformAdminOnly
    ResponseEntity<Void> deleteAny(@RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator,
            @PathVariable String id) {
        serviceAccounts.deleteAnyServiceAccount(operator.account(), id);
        return ResponseEntity.noContent().build();
    }

    private static String commentOf(ReviewRequest request) {
        return request == null ? null : request.comment();
    }

    /** Which rule refused it, as a code the page turns into a message in the person's language. */
    @ExceptionHandler(ServiceAccountRuleViolation.class)
    ResponseEntity<ErrorResponse> ruleBroken(ServiceAccountRuleViolation violation) {
        return switch (violation.rule()) {
            case NAME_REQUIRED -> refuse(HttpStatus.BAD_REQUEST, "SERVICE_ACCOUNT_NAME_REQUIRED", "Enter a name");
            case PURPOSE_REQUIRED -> refuse(HttpStatus.BAD_REQUEST, "SERVICE_ACCOUNT_PURPOSE_REQUIRED",
                    "Enter a purpose");
            case ROLE_NOT_ALLOWED -> refuse(HttpStatus.BAD_REQUEST, "SERVICE_ACCOUNT_ROLE_NOT_ALLOWED",
                    "A service account can only be Read or Write");
            case WORKSPACE_ARCHIVED -> refuse(HttpStatus.FORBIDDEN, "WORKSPACE_ARCHIVED",
                    "The workspace is archived");
            case NOT_PENDING -> refuse(HttpStatus.CONFLICT, "SERVICE_ACCOUNT_NOT_PENDING",
                    "Only a request waiting for approval can be withdrawn, approved or rejected");
            case NOT_ACTIVE -> refuse(HttpStatus.CONFLICT, "SERVICE_ACCOUNT_NOT_ACTIVE",
                    "Only a service account in effect can have keys or be deleted");
        };
    }

    @ExceptionHandler(ServiceAccountNameTakenException.class)
    ResponseEntity<ErrorResponse> nameTaken() {
        return refuse(HttpStatus.CONFLICT, "SERVICE_ACCOUNT_NAME_TAKEN",
                "A service account with this name already exists");
    }

    @ExceptionHandler(ServiceAccountNotFoundException.class)
    ResponseEntity<ErrorResponse> notFound() {
        return refuse(HttpStatus.NOT_FOUND, "SERVICE_ACCOUNT_NOT_FOUND", "No such service account in this workspace");
    }

    @ExceptionHandler(ApiKeyNotFoundException.class)
    ResponseEntity<ErrorResponse> keyNotFound() {
        return refuse(HttpStatus.NOT_FOUND, "API_KEY_NOT_FOUND", "No such key of this service account");
    }

    private static ResponseEntity<ErrorResponse> refuse(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(code, message));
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

    /** A list row, and the first key when a platform admin created it in effect. */
    record NewServiceAccountResponse(@JsonUnwrapped ServiceAccountItem serviceAccount, IssuedApiKey initialKey) {

        static NewServiceAccountResponse of(NewServiceAccount added) {
            return new NewServiceAccountResponse(added.serviceAccount(), added.initialKey());
        }
    }

    /** {@code comment}: the reviewer's note; may be left out, null or blank. */
    record ReviewRequest(String comment) {
    }

    /** {@code code} tells the page which message to show in the person's language. */
    record ErrorResponse(String code, String message) {
    }
}
