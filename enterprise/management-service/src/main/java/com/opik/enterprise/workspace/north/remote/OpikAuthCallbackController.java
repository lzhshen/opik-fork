package com.opik.enterprise.workspace.north.remote;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Entry points Opik's backend calls back on every request (CAP-OPIK-AUTH; Opik's {@code RemoteAuthService}).
 * <p>
 * EN-01 skeleton: there is no login (EN-02) and no access decision (EN-03) yet, so the service fails closed and
 * refuses every callback. The workspace-id lookup is answered 400 rather than with an id, because answering it would
 * let Opik serve its PUBLIC_ENDPOINTS (e.g. {@code GET /v1/private/projects}) with {@code Visibility.PUBLIC}
 * (opik-permission-mapping.md §8).
 */
@RestController
class OpikAuthCallbackController {

    @PostMapping(path = {"/opik/auth-session", "/opik/auth"})
    ResponseEntity<OpikErrorResponse> authenticate() {
        return refuse(HttpStatus.UNAUTHORIZED, "Not authenticated");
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

    /** Opik's {@code ReactServiceErrorResponse} envelope: Opik reads {@code msg} into its own error message. */
    record OpikErrorResponse(String msg, int code) {
    }
}
