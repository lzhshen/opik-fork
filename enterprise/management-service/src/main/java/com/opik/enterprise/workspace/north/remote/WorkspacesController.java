package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.shared.Operator;
import com.opik.enterprise.shared.PlatformAdminOnly;
import com.opik.enterprise.workspace.domain.workspace.CandidateNotAdmissibleException;
import com.opik.enterprise.workspace.domain.workspace.InvalidWorkspaceNameException;
import com.opik.enterprise.workspace.north.local.WorkspaceAppService;
import com.opik.enterprise.workspace.pl.WorkspaceSummary;
import com.opik.enterprise.workspace.south.port.PeopleUnavailableException;
import com.opik.enterprise.workspace.south.port.WorkspaceNameTakenException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The admin console's workspaces: the list and creating one (US-WS-01), appointing a manager (US-WS-02). Platform
 * admins only.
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

    @PostMapping("/enterprise-api/workspaces")
    @ResponseStatus(HttpStatus.CREATED)
    WorkspaceSummary create(@RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator,
            @RequestBody CreateWorkspaceRequest request) {
        return workspaces.createWorkspace(operator.account(), request.name(), request.firstManagerAccount());
    }

    @PostMapping("/enterprise-api/workspaces/{workspaceName}/managers")
    WorkspaceSummary assignManager(@RequestAttribute(Operator.REQUEST_ATTRIBUTE) Operator operator,
            @PathVariable String workspaceName, @RequestBody AssignManagerRequest request) {
        return workspaces.assignManager(operator.account(), workspaceName, request.account());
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

    /** Who the first manager is cannot be checked, so nothing is created. */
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
