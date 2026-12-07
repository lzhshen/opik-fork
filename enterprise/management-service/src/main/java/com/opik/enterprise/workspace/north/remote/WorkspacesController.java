package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.shared.Operator;
import com.opik.enterprise.shared.PlatformAdminOnly;
import com.opik.enterprise.workspace.north.local.WorkspaceAppService;
import com.opik.enterprise.workspace.pl.WorkspaceSummary;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The admin console's workspaces (US-WS-01): the list and creating one. Platform admins only. */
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

    /** {@code firstManagerAccount} may be left out: a workspace can be created without a manager. */
    record CreateWorkspaceRequest(String name, String firstManagerAccount) {
    }
}
