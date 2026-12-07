package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.pl.VerifiedEmployee;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * fixtures.md seeded into the real MySQL: the three workspaces and their memberships go straight into the tables
 * (workspace management arrives with US-WS-*), people sign in through {@link IdentityAppService} like a real login.
 */
final class AccessFixtures {

    static final String RD = "rd-agent-platform";
    static final String CS = "cs-chatbot";
    static final String RISK = "risk-llm-eval";

    private final JdbcTemplate jdbc;
    private final IdentityAppService identity;

    AccessFixtures(JdbcTemplate jdbc, IdentityAppService identity) {
        this.jdbc = jdbc;
        this.identity = identity;
    }

    void seedWorkspaces() {
        workspace(RD, "ACTIVE");
        workspace(CS, "ACTIVE");
        workspace(RISK, "ACTIVE");
        member(RD, "li.na", "manage");
        member(RD, "wang.lei", "write");
        member(RD, "liu.yang", "read");
        member(CS, "zhou.ting", "manage");
        member(CS, "li.na", "write");
        member(CS, "chen.jing", "annotate");
        member(RISK, "sun.hao", "manage");
    }

    void workspace(String name, String status) {
        jdbc.update("INSERT IGNORE INTO workspace (id, name, status, created_at) VALUES (?, ?, ?, NOW(3))",
                UUID.randomUUID().toString(), name, status);
    }

    void member(String workspace, String account, String roleId) {
        jdbc.update("INSERT IGNORE INTO workspace_member (workspace_id, account, role_id) "
                + "SELECT id, ?, ? FROM workspace WHERE name = ?", account, roleId, workspace);
    }

    String workspaceId(String name) {
        return jdbc.queryForObject("SELECT id FROM workspace WHERE name = ?", String.class, name);
    }

    /** Signs the person in and returns the session token Opik would forward in the {@code sessionToken} cookie. */
    String signIn(String account) {
        return identity.signIn(new VerifiedEmployee(account, account, "fixtures")).token();
    }
}
