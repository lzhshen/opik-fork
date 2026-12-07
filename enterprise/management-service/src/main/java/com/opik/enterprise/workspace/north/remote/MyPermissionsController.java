package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.workspace.north.local.MyPermissionsAppService;
import com.opik.enterprise.workspace.north.local.MyPermissionsAppService.Answer;
import com.opik.enterprise.workspace.pl.MyPermissions;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** The page asks what the signed-in person may do in a workspace, to show only the menus they can use (US-NAV-01). */
@RestController
class MyPermissionsController {

    private final MyPermissionsAppService myPermissions;

    MyPermissionsController(MyPermissionsAppService myPermissions) {
        this.myPermissions = myPermissions;
    }

    @GetMapping("/enterprise-api/workspaces/{workspaceName}/my-permissions")
    ResponseEntity<MyPermissions> myPermissions(
            @PathVariable String workspaceName,
            @CookieValue(name = "sessionToken", required = false) String sessionToken) {
        Answer answer = myPermissions.getMyPermissions(sessionToken, workspaceName);
        return switch (answer.outcome()) {
            case GRANTED -> ResponseEntity.ok(answer.permissions());
            case UNAUTHENTICATED -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            case FORBIDDEN -> ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        };
    }
}
