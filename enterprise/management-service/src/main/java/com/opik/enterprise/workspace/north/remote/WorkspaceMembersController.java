package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.workspace.north.local.Guarded;
import com.opik.enterprise.workspace.north.local.WorkspaceMembersAppService;
import com.opik.enterprise.workspace.pl.MyPermissions;
import com.opik.enterprise.workspace.pl.WorkspaceMember;
import com.opik.enterprise.workspace.pl.WorkspaceOverview;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Access management's member list and the page's "what may I do here" (US-MEM-01); the overview's numbers and managers
 * (US-OVW-01).
 */
@RestController
class WorkspaceMembersController {

    private final WorkspaceMembersAppService members;

    WorkspaceMembersController(WorkspaceMembersAppService members) {
        this.members = members;
    }

    @GetMapping("/enterprise-api/workspaces/{workspaceName}/members")
    ResponseEntity<List<WorkspaceMember>> listMembers(@PathVariable String workspaceName,
            @CookieValue(name = "sessionToken", required = false) String sessionToken) {
        return respond(members.listMembers(sessionToken, workspaceName));
    }

    @GetMapping("/enterprise-api/workspaces/{workspaceName}/permissions")
    ResponseEntity<MyPermissions> getMyPermissions(@PathVariable String workspaceName,
            @CookieValue(name = "sessionToken", required = false) String sessionToken) {
        return respond(members.getMyPermissions(sessionToken, workspaceName));
    }

    @GetMapping("/enterprise-api/workspaces/{workspaceName}/summary")
    ResponseEntity<WorkspaceOverview> getWorkspaceSummary(@PathVariable String workspaceName,
            @CookieValue(name = "sessionToken", required = false) String sessionToken) {
        return respond(members.getWorkspaceSummary(sessionToken, workspaceName));
    }

    private static <T> ResponseEntity<T> respond(Guarded<T> answer) {
        return switch (answer.outcome()) {
            case ALLOWED -> ResponseEntity.ok(answer.value());
            case UNAUTHENTICATED -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            case FORBIDDEN -> ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        };
    }
}
