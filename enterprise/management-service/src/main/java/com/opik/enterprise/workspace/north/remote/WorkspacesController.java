package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.shared.PlatformAdminOnly;
import com.opik.enterprise.workspace.north.local.WorkspaceAppService;
import com.opik.enterprise.workspace.pl.WorkspaceSummary;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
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
    ResponseEntity<Void> create() {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }
}
