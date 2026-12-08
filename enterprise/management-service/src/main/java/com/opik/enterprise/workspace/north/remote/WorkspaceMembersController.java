package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.workspace.domain.role.UnknownRoleException;
import com.opik.enterprise.workspace.domain.workspace.CandidateNotAdmissibleException;
import com.opik.enterprise.workspace.domain.workspace.CannotModifySelfException;
import com.opik.enterprise.workspace.domain.workspace.LastManagerException;
import com.opik.enterprise.workspace.domain.workspace.MemberAlreadyInWorkspaceException;
import com.opik.enterprise.workspace.domain.workspace.MemberNotFoundException;
import com.opik.enterprise.workspace.domain.workspace.NoOneToAddException;
import com.opik.enterprise.workspace.north.local.Guarded;
import com.opik.enterprise.workspace.north.local.WorkspaceMembersAppService;
import com.opik.enterprise.workspace.pl.AssignableRole;
import com.opik.enterprise.workspace.pl.MyPermissions;
import com.opik.enterprise.workspace.pl.WorkspaceMember;
import com.opik.enterprise.workspace.pl.WorkspaceOverview;
import com.opik.enterprise.workspace.south.port.PeopleUnavailableException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Access management's member list and the page's "what may I do here" (US-MEM-01); adding members (US-MEM-02); the
 * overview's numbers and managers (US-OVW-01); changing a member's role and removing them (US-MEM-03); the roles a
 * member may be given, custom ones included (US-ROLE-04).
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

    @GetMapping("/enterprise-api/workspaces/{workspaceName}/roles")
    ResponseEntity<List<AssignableRole>> listAssignableRoles(@PathVariable String workspaceName,
            @CookieValue(name = "sessionToken", required = false) String sessionToken) {
        return respond(members.listAssignableRoles(sessionToken, workspaceName));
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

    @PutMapping("/enterprise-api/workspaces/{workspaceName}/members/{account}/role")
    ResponseEntity<WorkspaceMember> changeMemberRole(@PathVariable String workspaceName, @PathVariable String account,
            @CookieValue(name = "sessionToken", required = false) String sessionToken,
            @RequestBody ChangeRoleRequest request) {
        return respond(members.changeMemberRole(sessionToken, workspaceName, account, request.roleId()));
    }

    @DeleteMapping("/enterprise-api/workspaces/{workspaceName}/members/{account}")
    ResponseEntity<Void> removeMember(@PathVariable String workspaceName, @PathVariable String account,
            @CookieValue(name = "sessionToken", required = false) String sessionToken) {
        Guarded<Void> answer = members.removeMember(sessionToken, workspaceName, account);
        return answer.outcome() == Guarded.Outcome.ALLOWED ? ResponseEntity.noContent().build() : respond(answer);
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

    /** Someone picked already belongs here: nobody in the batch is added. */
    @ExceptionHandler(MemberAlreadyInWorkspaceException.class)
    ResponseEntity<ErrorResponse> alreadyAMember() {
        return refuse(HttpStatus.CONFLICT, "ALREADY_A_MEMBER", "Someone picked is already a member of the workspace");
    }

    /** Someone picked is a platform admin or not in the employee directory: nobody in the batch is added. */
    @ExceptionHandler(CandidateNotAdmissibleException.class)
    ResponseEntity<ErrorResponse> notAdmissible() {
        return refuse(HttpStatus.BAD_REQUEST, "NOT_ADMISSIBLE",
                "Only employees who are not platform admins can be members");
    }

    @ExceptionHandler(NoOneToAddException.class)
    ResponseEntity<ErrorResponse> noOneToAdd() {
        return refuse(HttpStatus.BAD_REQUEST, "NO_ONE_TO_ADD", "Pick at least one person to add");
    }

    @ExceptionHandler(UnknownRoleException.class)
    ResponseEntity<ErrorResponse> unknownRole() {
        return refuse(HttpStatus.BAD_REQUEST, "UNKNOWN_ROLE", "No such role");
    }

    /** A manager may neither change their own role nor remove themselves (rule 3). */
    @ExceptionHandler(CannotModifySelfException.class)
    ResponseEntity<ErrorResponse> cannotModifySelf() {
        return refuse(HttpStatus.BAD_REQUEST, "CANNOT_MODIFY_SELF", "You cannot change or remove yourself");
    }

    /** Only a platform admin may leave a workspace without a manager (rule 2). */
    @ExceptionHandler(LastManagerException.class)
    ResponseEntity<ErrorResponse> lastManager() {
        return refuse(HttpStatus.CONFLICT, "LAST_MANAGER", "A workspace must keep at least one manager");
    }

    @ExceptionHandler(MemberNotFoundException.class)
    ResponseEntity<ErrorResponse> notAMember() {
        return refuse(HttpStatus.NOT_FOUND, "NOT_A_MEMBER", "Not a member of this workspace");
    }

    /** Who the people picked are cannot be checked, so nobody is added. */
    @ExceptionHandler(PeopleUnavailableException.class)
    ResponseEntity<ErrorResponse> directoryUnavailable() {
        return refuse(HttpStatus.SERVICE_UNAVAILABLE, "DIRECTORY_UNAVAILABLE",
                "The employee directory is temporarily unavailable");
    }

    private static ResponseEntity<ErrorResponse> refuse(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(code, message));
    }

    private static <T> ResponseEntity<T> respond(Guarded<T> answer) {
        return switch (answer.outcome()) {
            case ALLOWED -> ResponseEntity.ok(answer.value());
            case UNAUTHENTICATED -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            case FORBIDDEN -> ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        };
    }

    /** {@code code} tells the page which message to show in the person's language. */
    record ErrorResponse(String code, String message) {
    }

    /** The member now holds the role {@code roleId}. */
    record ChangeRoleRequest(String roleId) {
    }

    /** Everyone in {@code accounts} joins with the role {@code roleId}. */
    record AddMembersRequest(List<String> accounts, String roleId) {
    }
}
