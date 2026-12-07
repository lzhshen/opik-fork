package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.pl.VerifiedEmployee;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * fixtures.md seeded into the real MySQL: the three workspaces and their memberships go straight into the tables
 * (workspace management arrives with US-WS-*), people sign in through {@link IdentityAppService} like a real login.
 */
public final class AccessFixtures {

    public static final String RD = "rd-agent-platform";
    public static final String CS = "cs-chatbot";
    public static final String RISK = "risk-llm-eval";

    private final JdbcTemplate jdbc;
    private final IdentityAppService identity;

    public AccessFixtures(JdbcTemplate jdbc, IdentityAppService identity) {
        this.jdbc = jdbc;
        this.identity = identity;
    }

    public void seedWorkspaces() {
        workspace(RD, "ACTIVE", "2026-11-03 09:00:00");
        workspace(CS, "ACTIVE", "2026-11-08 09:00:00");
        workspace(RISK, "ACTIVE", "2026-11-20 09:00:00");
        member(RD, "li.na", "manage");
        member(RD, "wang.lei", "write");
        member(RD, "liu.yang", "read");
        member(CS, "zhou.ting", "manage");
        member(CS, "li.na", "write");
        member(CS, "chen.jing", "annotate");
        member(RISK, "sun.hao", "manage");
    }

    public void workspace(String name, String status) {
        jdbc.update("INSERT IGNORE INTO workspace (id, name, status, created_at) VALUES (?, ?, ?, NOW(3))",
                UUID.randomUUID().toString(), name, status);
    }

    /** A workspace created on the day fixtures.md gives it, so "oldest first" is the fixtures' order. */
    public void workspace(String name, String status, String createdAt) {
        jdbc.update("INSERT IGNORE INTO workspace (id, name, status, created_at) VALUES (?, ?, ?, ?)",
                UUID.randomUUID().toString(), name, status, createdAt);
    }

    public void member(String workspace, String account, String roleId) {
        jdbc.update("INSERT IGNORE INTO workspace_member (workspace_id, account, role_id) "
                + "SELECT id, ?, ? FROM workspace WHERE name = ?", account, roleId, workspace);
    }

    /** A membership that began at the given time ({@code joinedAt}, UTC, {@code yyyy-MM-dd HH:mm:ss}). */
    public void member(String workspace, String account, String roleId, String joinedAt) {
        jdbc.update("INSERT IGNORE INTO workspace_member (workspace_id, account, role_id, joined_at) "
                + "SELECT id, ?, ?, ? FROM workspace WHERE name = ?", account, roleId, joinedAt, workspace);
    }

    public void removeMember(String workspace, String account) {
        jdbc.update("DELETE m FROM workspace_member m JOIN workspace w ON w.id = m.workspace_id "
                + "WHERE w.name = ? AND m.account = ?", workspace, account);
    }

    public void setStatus(String workspace, String status) {
        jdbc.update("UPDATE workspace SET status = ? WHERE name = ?", status, workspace);
    }

    public String workspaceId(String name) {
        return jdbc.queryForObject("SELECT id FROM workspace WHERE name = ?", String.class, name);
    }

    /** Signs the person in and returns the session token Opik would forward in the {@code sessionToken} cookie. */
    public String signIn(String account) {
        return identity.signIn(new VerifiedEmployee(account, account, "fixtures")).token();
    }

    /** Signs the person in with the name and department the identity source vouches for (fixtures.md). */
    public String signIn(String account, String name, String department) {
        return identity.signIn(new VerifiedEmployee(account, name, department)).token();
    }
}
