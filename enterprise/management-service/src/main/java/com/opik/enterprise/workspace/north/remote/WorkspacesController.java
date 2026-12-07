package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.shared.Operator;
import com.opik.enterprise.shared.PlatformAdminOnly;
import com.opik.enterprise.workspace.domain.workspace.AlreadyManagerException;
import com.opik.enterprise.workspace.domain.workspace.CandidateNotAdmissibleException;
import com.opik.enterprise.workspace.domain.workspace.InvalidWorkspaceNameException;
import com.opik.enterprise.workspace.domain.workspace.LastActiveWorkspaceException;
import com.opik.enterprise.workspace.domain.workspace.NotAManagerException;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceArchivedException;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceNotArchivedException;
import com.opik.enterprise.workspace.north.local.WorkspaceAppService;
import com.opik.enterprise.workspace.north.local.WorkspaceNotFoundException;
import com.opik.enterprise.workspace.pl.WorkspaceCounts;
import com.opik.enterprise.workspace.pl.WorkspaceDetail;
import com.opik.enterprise.workspace.pl.WorkspaceSummary;
import com.opik.enterprise.workspace.south.port.PeopleUnavailableException;
import com.opik.enterprise.workspace.south.port.WorkspaceNameTakenException;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The admin console's workspaces: the list and creating one (US-WS-01), appointing a manager (US-WS-02), one
 * workspace's detail and revoking a manager (US-WS-03), the overview's numbers (US-ADM-01), and how many workspaces
 * people are in for the user list (US-USR-01), archiving and restoring (US-WS-04). Platform admins only.
 */
@RestController
@PlatformAdminOnly
class WorkspacesController {

    private final WorkspaceAppService workspaces;

    WorkspacesController(WorkspaceAppService workspaces) {
        this.workspaces = workspaces;
    }

    @GetMapping("/enterprise-api/workspaces")
    List<WorkspaceSummary> list() {
        return workspaces.listWorkspaces();
    }

    /** How many non-archived workspaces each listed account is in (US-USR-01's user list). */
    @GetMapping("/enterprise-api/workspaces/member-counts")
    Map<String, Integer> countWorkspacesOf(
            @RequestParam(name = "accounts", required = false) List<String> accounts) {
        return accounts == null ? Map.of() : workspaces.countWorkspacesOf(accounts);
    }

    /** The admin console overview's workspace card and its "no manager" to-do (US-ADM-01). */
    @GetMapping("/enterprise-api/workspaces/summary")
    WorkspaceCounts summary() {
        return workspaces.getWorkspaceSummary();
    }

    @GetMapping("/enterprise-api/workspaces/{workspaceName}")
    WorkspaceDetail detail(@PathVariable String workspaceName) {
        return workspaces.getWorkspace(workspaceName);
    }

    @PostMapping("/enterprise-api/workspaces")
    @ResponseStatus(HttpStatus.CREATED)
    WorkspaceSummary create(@RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator,
            @RequestBody CreateWorkspaceRequest request) {
        return workspaces.createWorkspace(operator.account(), request.name(), request.firstManagerAccount());
    }

    @PostMapping("/enterprise-api/workspaces/{workspaceName}/managers")
    ResponseEntity<?> assignManager(@RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator,
            @PathVariable String workspaceName, @RequestBody AssignManagerRequest request) {
        if (request.account() == null || request.account().isBlank()) {
            return refuse(HttpStatus.BAD_REQUEST, "ACCOUNT_REQUIRED", "Choose the person to appoint");
        }
        try {
            return ResponseEntity.ok(workspaces.assignManager(operator.account(), workspaceName, request.account()));
        } catch (CandidateNotAdmissibleException e) {
            return refuse(HttpStatus.BAD_REQUEST, "MANAGER_NOT_ADMISSIBLE",
                    "A manager must be an employee who is not a platform admin");
        }
    }

    @DeleteMapping("/enterprise-api/workspaces/{workspaceName}/managers/{account}")
    WorkspaceDetail revokeManager(@RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator,
            @PathVariable String workspaceName, @PathVariable String account) {
        return workspaces.revokeManager(operator.account(), workspaceName, account);
    }

    @PostMapping("/enterprise-api/workspaces/{workspaceName}/archive")
    WorkspaceDetail archive(@RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator,
            @PathVariable String workspaceName) {
        return workspaces.archiveWorkspace(operator.account(), workspaceName);
    }

    @PostMapping("/enterprise-api/workspaces/{workspaceName}/restore")
    WorkspaceDetail restore(@RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator,
            @PathVariable String workspaceName) {
        return workspaces.restoreWorkspace(operator.account(), workspaceName);
    }

    @ExceptionHandler(InvalidWorkspaceNameException.class)
    ResponseEntity<ErrorResponse> invalidName() {
        return refuse(HttpStatus.BAD_REQUEST, "INVALID_WORKSPACE_NAME",
                "Use at least 3 lowercase letters, numbers or dashes");
    }

    @ExceptionHandler(WorkspaceNameTakenException.class)
    ResponseEntity<ErrorResponse> nameTaken() {
        return refuse(HttpStatus.CONFLICT, "WORKSPACE_NAME_TAKEN", "A workspace with this name already exists");
    }

    @ExceptionHandler(CandidateNotAdmissibleException.class)
    ResponseEntity<ErrorResponse> firstManagerNotAdmissible() {
        return refuse(HttpStatus.BAD_REQUEST, "FIRST_MANAGER_NOT_ADMISSIBLE",
                "The first manager must be an employee who is not a platform admin");
    }

    @ExceptionHandler(WorkspaceNotFoundException.class)
    ResponseEntity<ErrorResponse> workspaceNotFound() {
        return refuse(HttpStatus.NOT_FOUND, "WORKSPACE_NOT_FOUND", "There is no workspace with this name");
    }

    @ExceptionHandler(WorkspaceArchivedException.class)
    ResponseEntity<ErrorResponse> workspaceArchived() {
        return refuse(HttpStatus.CONFLICT, "WORKSPACE_ARCHIVED", "The workspace is archived");
    }

    @ExceptionHandler(LastActiveWorkspaceException.class)
    ResponseEntity<ErrorResponse> lastActiveWorkspace() {
        return refuse(HttpStatus.CONFLICT, "LAST_ACTIVE_WORKSPACE", "At least one workspace must stay unarchived");
    }

    @ExceptionHandler(WorkspaceNotArchivedException.class)
    ResponseEntity<ErrorResponse> workspaceNotArchived() {
        return refuse(HttpStatus.CONFLICT, "WORKSPACE_NOT_ARCHIVED", "The workspace is not archived");
    }

    @ExceptionHandler(AlreadyManagerException.class)
    ResponseEntity<ErrorResponse> alreadyManager() {
        return refuse(HttpStatus.CONFLICT, "ALREADY_MANAGER", "Already a manager of this workspace");
    }

    @ExceptionHandler(NotAManagerException.class)
    ResponseEntity<ErrorResponse> notAManager() {
        return refuse(HttpStatus.CONFLICT, "NOT_A_MANAGER", "Not a manager of this workspace");
    }

    /** Who the first manager or the manager to appoint is cannot be checked, so nothing changes. */
    @ExceptionHandler(PeopleUnavailableException.class)
    ResponseEntity<ErrorResponse> directoryUnavailable() {
        return refuse(HttpStatus.SERVICE_UNAVAILABLE, "DIRECTORY_UNAVAILABLE",
                "The employee directory is temporarily unavailable");
    }

    private static ResponseEntity<ErrorResponse> refuse(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(code, message));
    }

    /** {@code code} tells the page which message to show in the person's language. */
    record ErrorResponse(String code, String message) {
    }

    /** The account of the person to appoint. */
    record AssignManagerRequest(String account) {
    }

    /** {@code firstManagerAccount} may be left out: a workspace can be created without a manager. */
    record CreateWorkspaceRequest(String name, String firstManagerAccount) {
    }
}
