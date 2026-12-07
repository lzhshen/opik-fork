package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.workspace.north.local.Guarded;
import com.opik.enterprise.workspace.north.local.WorkspaceMembersAppService;
import com.opik.enterprise.workspace.pl.MyPermissions;
import com.opik.enterprise.workspace.pl.WorkspaceMember;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Access management's member list and the page's "what may I do here" (US-MEM-01); adding members (US-MEM-02). */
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

    @PostMapping("/enterprise-api/workspaces/{workspaceName}/members")
    ResponseEntity<List<WorkspaceMember>> addMembers(@PathVariable String workspaceName,
            @CookieValue(name = "sessionToken", required = false) String sessionToken,
            @RequestBody AddMembersRequest request) {
        Guarded<List<WorkspaceMember>> answer = members.addMembers(sessionToken, workspaceName, request.accounts(),
                request.roleId());
        return answer.outcome() == Guarded.Outcome.ALLOWED
                ? ResponseEntity.status(HttpStatus.CREATED).body(answer.value())
                : respond(answer);
    }

    @GetMapping("/enterprise-api/workspaces/{workspaceName}/permissions")
    ResponseEntity<MyPermissions> getMyPermissions(@PathVariable String workspaceName,
            @CookieValue(name = "sessionToken", required = false) String sessionToken) {
        return respond(members.getMyPermissions(sessionToken, workspaceName));
    }

    private static <T> ResponseEntity<T> respond(Guarded<T> answer) {
        return switch (answer.outcome()) {
            case ALLOWED -> ResponseEntity.ok(answer.value());
            case UNAUTHENTICATED -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            case FORBIDDEN -> ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        };
    }

    /** Everyone in {@code accounts} joins with the role {@code roleId}. */
    record AddMembersRequest(List<String> accounts, String roleId) {
    }
}
