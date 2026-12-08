package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.shared.SourceIp;
import com.opik.enterprise.workspace.north.local.AccessAppService;
import com.opik.enterprise.workspace.pl.CallbackAuthorization;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Entry points Opik's backend calls back on every request (CAP-OPIK-AUTH; Opik's {@code RemoteAuthService}).
 * <p>
 * Both the session callback and the API-key callback are answered by the access decision. The workspace-id lookup
 * is answered 400 rather than with an id, because answering it would let Opik serve its PUBLIC_ENDPOINTS (e.g.
 * {@code GET /v1/private/projects}) with {@code Visibility.PUBLIC} (opik-permission-mapping.md §8).
 */
@RestController
class OpikAuthCallbackController {

    private final AccessAppService access;
    private final OpikCallbackTranslator translator = new OpikCallbackTranslator();

    OpikAuthCallbackController(AccessAppService access) {
        this.access = access;
    }

    @PostMapping("/opik/auth-session")
    ResponseEntity<?> authenticateSession(
            @CookieValue(name = "sessionToken", required = false) String sessionToken,
            @RequestBody(required = false) OpikAuthRequest request, HttpServletRequest httpRequest) {
        OpikAuthRequest callback = request == null ? new OpikAuthRequest(null, null, null) : request;
        return answer(access.authorizeSession(sessionToken, callback.workspaceName(), callback.path(),
                translator.translate(callback.path(), callback.requiredPermissionsOrEmpty()),
                SourceIp.of(httpRequest)));
    }

    /** Opik forwards the caller's {@code Authorization} header as is: the service account key. */
    @PostMapping("/opik/auth")
    ResponseEntity<?> authenticateApiKey(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String apiKey,
            @RequestBody(required = false) OpikAuthRequest request, HttpServletRequest httpRequest) {
        OpikAuthRequest callback = request == null ? new OpikAuthRequest(null, null, null) : request;
        return answer(access.authorizeApiKey(apiKey, callback.workspaceName(), callback.path(),
                translator.translate(callback.path(), callback.requiredPermissionsOrEmpty()),
                SourceIp.of(httpRequest)));
    }

    private static ResponseEntity<?> answer(CallbackAuthorization authorization) {
        return switch (authorization.outcome()) {
            case ALLOWED -> ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                    .body(new OpikAuthResponse(authorization.account(), authorization.workspaceId(),
                            authorization.workspaceName()));
            case UNAUTHENTICATED -> refuse(HttpStatus.UNAUTHORIZED, "Not authenticated");
            case FORBIDDEN -> refuse(HttpStatus.FORBIDDEN, "Not allowed to access this workspace resource");
        };
    }

    @GetMapping("/workspaces/workspace-id")
    ResponseEntity<OpikErrorResponse> workspaceId() {
        return refuse(HttpStatus.BAD_REQUEST, "Workspace lookup is not available");
    }

    private static ResponseEntity<OpikErrorResponse> refuse(HttpStatus status, String message) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new OpikErrorResponse(message, status.value()));
    }

    /** Opik's {@code RemoteAuthService.AuthRequest}; {@code requiredPermissions} is left out when empty. */
    record OpikAuthRequest(String workspaceName, String path, List<String> requiredPermissions) {

        List<String> requiredPermissionsOrEmpty() {
            return requiredPermissions == null ? List.of() : requiredPermissions;
        }
    }

    /** Opik's {@code RemoteAuthService.AuthResponse}: the operator and the workspace the request acts in. */
    record OpikAuthResponse(String user, String workspaceId, String workspaceName) {
    }

    /** Opik's {@code ReactServiceErrorResponse} envelope: Opik reads {@code msg} into its own error message. */
    record OpikErrorResponse(String msg, int code) {
    }
}
