package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.workspace.north.local.MyWorkspacesAppService;
import com.opik.enterprise.workspace.pl.MyWorkspace;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The page asks which workspaces the signed-in person can enter, to decide where they land (US-AUTH-02). */
@RestController
class MyWorkspacesController {

    private final MyWorkspacesAppService myWorkspaces;

    MyWorkspacesController(MyWorkspacesAppService myWorkspaces) {
        this.myWorkspaces = myWorkspaces;
    }

    @GetMapping("/enterprise-api/workspaces/mine")
    ResponseEntity<List<MyWorkspace>> mine(
            @CookieValue(name = "sessionToken", required = false) String sessionToken) {
        return myWorkspaces.listMyWorkspaces(sessionToken)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }
}
