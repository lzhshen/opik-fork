package com.opik.enterprise.audit.north.remote;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.north.local.AuditEntry;
import com.opik.enterprise.audit.pl.AuditAction;
import com.opik.enterprise.audit.pl.AuditResult;
import com.opik.enterprise.audit.pl.AuditRecordView;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.north.remote.AccessFixtures;
import jakarta.servlet.http.Cookie;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * fixtures.md in the real MySQL, people signed in, and the management endpoints called the way the login page, the
 * admin console and access management call them; the audit trail is read back through {@link AuditAppService}.
 */
final class AuditScenario {

    static final String RAG_SEARCH_PURPOSE = "搜索服务运行时从提示词库读取提示词";

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final AuditAppService audit;
    private final ObjectMapper json = new ObjectMapper();
    final AccessFixtures fixtures;

    AuditScenario(MockMvc mockMvc, JdbcTemplate jdbc, IdentityAppService identity, AuditAppService audit) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.audit = audit;
        this.fixtures = new AccessFixtures(jdbc, identity);
    }

    /** Empties every table a scenario writes, then seeds fixtures.md's workspaces and memberships. */
    void reset() {
        jdbc.update("DELETE FROM audit_record");
        jdbc.update("DELETE FROM audit_setting");
        jdbc.update("DELETE FROM service_account_api_key");
        jdbc.update("DELETE FROM service_account");
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        jdbc.update("DELETE FROM workspace_role WHERE kind = 'CUSTOM'");
        jdbc.update("DELETE FROM identity_session");
        jdbc.update("DELETE FROM identity_user");
        fixtures.seedWorkspaces();
    }

    String signIn(String account, String name, String department) {
        return fixtures.signIn(account, name, department);
    }

    /** Forgets every record so far, so a scenario sees only what its When step leaves. */
    void forgetRecords() {
        jdbc.update("DELETE FROM audit_record");
    }

    /**
     * fixtures.md's seven audit samples, appended oldest first as they happened (Beijing time); two of them failed:
     * 吴强's sign-in and the deleted {@code ci-regression-eval} key.
     */
    void appendSamples() {
        sample("2026-11-18T18:30:00", "zhang.wei", "张伟", AuditAction.PLATFORM_SETTINGS_CHANGED, "审计日志保留期",
                null, "180 天", "10.20.1.8", AuditResult.SUCCESS);
        sample("2026-11-20T09:00:00", "zhang.wei", "张伟", AuditAction.WORKSPACE_CREATED, "risk-llm-eval", null,
                "首位管理者：孙浩", "10.20.1.8", AuditResult.SUCCESS);
        sample("2026-11-22T10:10:10", "zhang.wei", "张伟", AuditAction.CUSTOM_ROLE_CREATED, "评测员", null,
                "基于：标注", "10.20.1.8", AuditResult.SUCCESS);
        sample("2026-12-01T11:05:27", null, "ci-regression-eval", AuditAction.API_KEY_REJECTED, null,
                AccessFixtures.RD, "原因：使用了已删除的 Key", "10.30.8.15", AuditResult.FAILURE);
        sample("2026-12-01T16:02:13", "wu.qiang", "吴强", AuditAction.SIGN_IN_FAILED, null, null, "原因：身份源拒绝",
                "10.20.7.31", AuditResult.FAILURE);
        sample("2026-12-01T17:20:41", "zhou.ting", "周婷", AuditAction.MEMBER_ROLE_CHANGED, "陈静（chen.jing）",
                AccessFixtures.CS, "只读 → 标注", "10.20.5.12", AuditResult.SUCCESS);
        sample("2026-12-02T09:40:02", "li.na", "李娜", AuditAction.SERVICE_ACCOUNT_REQUESTED, "rag-search-prompts",
                AccessFixtures.RD, "角色：只读；用途：" + RAG_SEARCH_PURPOSE, "10.20.3.24", AuditResult.SUCCESS);
    }

    /** Appends one record that happened at this Beijing time. */
    void sample(String beijingTime, String account, String name, AuditAction action, String target, String workspace,
            String detail, String ip, AuditResult result) {
        audit.append(new AuditEntry(beijing(beijingTime), account, name, action, target, workspace, detail, ip,
                result));
    }

    static Instant beijing(String localTime) {
        return LocalDateTime.parse(localTime).atZone(ZoneId.of("Asia/Shanghai")).toInstant();
    }

    /** Every record, newest first. */
    List<AuditRecordView> records() {
        return audit.listRecords();
    }

    /** "Sign in with company account" in the browser, through the stub identity source; the callback's response. */
    MvcResult signInThroughIdentitySource(String account) throws Exception {
        MockHttpServletResponse start = mockMvc.perform(get("/enterprise-api/auth/sign-in").param("account", account))
                .andReturn().getResponse();
        URI callback = URI.create(start.getRedirectedUrl());
        return mockMvc.perform(get(callback.getRawPath() + "?" + Optional.ofNullable(callback.getRawQuery()).orElse(""))
                .cookie(start.getCookies())).andReturn();
    }

    MvcResult signOut(String session) throws Exception {
        return call(session, post("/enterprise-api/auth/sign-out"));
    }

    MvcResult call(String session, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.cookie(new Cookie("sessionToken", session))).andReturn();
    }

    MvcResult send(String session, MockHttpServletRequestBuilder request, Object body) throws Exception {
        return call(session, request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    MvcResult addMembers(String session, String workspace, String roleId, String... accounts) throws Exception {
        return send(session, post("/enterprise-api/workspaces/{w}/members", workspace),
                Map.of("accounts", List.of(accounts), "roleId", roleId));
    }

    MvcResult changeMemberRole(String session, String workspace, String account, String roleId) throws Exception {
        return send(session, put("/enterprise-api/workspaces/{w}/members/{a}/role", workspace, account),
                Map.of("roleId", roleId));
    }

    MvcResult removeMember(String session, String workspace, String account) throws Exception {
        return call(session, delete("/enterprise-api/workspaces/{w}/members/{a}", workspace, account));
    }

    MvcResult assignManager(String session, String workspace, String account) throws Exception {
        return send(session, post("/enterprise-api/workspaces/{w}/managers", workspace), Map.of("account", account));
    }

    MvcResult revokeManager(String session, String workspace, String account) throws Exception {
        return call(session, delete("/enterprise-api/workspaces/{w}/managers/{a}", workspace, account));
    }

    MvcResult createCustomRole(String session, String name, String baseRole) throws Exception {
        return send(session, post("/enterprise-api/roles"), customRole(name, baseRole));
    }

    MvcResult reviseCustomRole(String session, String roleId, String name, String baseRole) throws Exception {
        return send(session, put("/enterprise-api/roles/{id}", roleId), customRole(name, baseRole));
    }

    MvcResult deleteCustomRole(String session, String roleId) throws Exception {
        return call(session, delete("/enterprise-api/roles/{id}", roleId));
    }

    private static Map<String, Object> customRole(String name, String baseRole) {
        return Map.of("name", name, "description", "", "baseRole", baseRole, "added", List.of(), "removed",
                List.of());
    }

    MvcResult changePlatformRole(String session, String account, String platformRole) throws Exception {
        return send(session, put("/enterprise-api/users/{a}/platform-role", account),
                Map.of("platformRole", platformRole));
    }

    MvcResult deactivate(String session, String account) throws Exception {
        return call(session, post("/enterprise-api/users/{a}/deactivate", account));
    }

    MvcResult reactivate(String session, String account) throws Exception {
        return call(session, post("/enterprise-api/users/{a}/reactivate", account));
    }

    /** A workspace manager's application, or a platform admin's creation; {@code name} may be blank. */
    MvcResult applyServiceAccount(String session, String workspace, String name, String role, String purpose)
            throws Exception {
        return send(session, post("/enterprise-api/workspaces/{w}/service-accounts", workspace),
                Map.of("name", name, "role", role, "purpose", purpose));
    }

    /** Applies (or, for a platform admin, creates) and answers the new service account's id. */
    String serviceAccount(String session, String workspace, String name, String role, String purpose)
            throws Exception {
        return field(applyServiceAccount(session, workspace, name, role, purpose), "id");
    }

    MvcResult approve(String session, String serviceAccountId, String comment) throws Exception {
        return send(session, post("/enterprise-api/service-accounts/{id}/approve", serviceAccountId),
                Map.of("comment", comment));
    }

    MvcResult reject(String session, String serviceAccountId, String comment) throws Exception {
        return send(session, post("/enterprise-api/service-accounts/{id}/reject", serviceAccountId),
                Map.of("comment", comment));
    }

    MvcResult withdraw(String session, String workspace, String serviceAccountId) throws Exception {
        return call(session, delete("/enterprise-api/workspaces/{w}/service-accounts/{id}", workspace,
                serviceAccountId));
    }

    MvcResult deleteServiceAccount(String session, String workspace, String serviceAccountId) throws Exception {
        return call(session, post("/enterprise-api/workspaces/{w}/service-accounts/{id}/delete", workspace,
                serviceAccountId));
    }

    MvcResult issueKey(String session, String workspace, String serviceAccountId) throws Exception {
        return call(session, post("/enterprise-api/workspaces/{w}/service-accounts/{id}/keys", workspace,
                serviceAccountId));
    }

    MvcResult revokeKey(String session, String workspace, String serviceAccountId, String keyId) throws Exception {
        return call(session, delete("/enterprise-api/workspaces/{w}/service-accounts/{id}/keys/{k}", workspace,
                serviceAccountId, keyId));
    }

    MvcResult createWorkspace(String session, String name, String firstManagerAccount) throws Exception {
        return send(session, post("/enterprise-api/workspaces"),
                Map.of("name", name, "firstManagerAccount", firstManagerAccount));
    }

    MvcResult archive(String session, String workspace) throws Exception {
        return call(session, post("/enterprise-api/workspaces/{w}/archive", workspace));
    }

    MvcResult restore(String session, String workspace) throws Exception {
        return call(session, post("/enterprise-api/workspaces/{w}/restore", workspace));
    }

    /** Opik's API-key callback for a request needing these permissions, as it comes from {@code sourceIp}. */
    MvcResult opikKeyCallback(String key, String workspace, String sourceIp, String... permissions)
            throws Exception {
        return opikKeyCallback(key, workspace, "/v1/private/any", sourceIp, permissions);
    }

    /**
     * Opik's session callback for a request to {@code path} needing these permissions (none: Opik declared no name),
     * as it comes from {@code sourceIp} with the person's {@code sessionToken} cookie.
     */
    MvcResult opikSessionCallback(String session, String workspace, String path, String sourceIp,
            String... permissions) throws Exception {
        MockHttpServletRequestBuilder request = post("/opik/auth-session").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("workspaceName", workspace, "path", path,
                        "requiredPermissions", List.of(permissions))))
                .with(peer -> {
                    peer.setRemoteAddr(sourceIp);
                    return peer;
                });
        if (session != null) {
            request.cookie(new Cookie("sessionToken", session));
        }
        return mockMvc.perform(request).andReturn();
    }

    /** Opik's API-key callback for a request to {@code path} needing these permissions, from {@code sourceIp}. */
    MvcResult opikKeyCallback(String key, String workspace, String path, String sourceIp, String[] permissions)
            throws Exception {
        MockHttpServletRequestBuilder request = post("/opik/auth").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("workspaceName", workspace, "path", path,
                        "requiredPermissions", List.of(permissions))))
                .with(peer -> {
                    peer.setRemoteAddr(sourceIp);
                    return peer;
                });
        if (key != null) {
            request.header(HttpHeaders.AUTHORIZATION, key);
        }
        return mockMvc.perform(request).andReturn();
    }

    /** The records once at least {@code count} are there; records written after answering may take a moment. */
    List<AuditRecordView> awaitRecords(int count) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5_000;
        List<AuditRecordView> records = records();
        while (records.size() < count && System.currentTimeMillis() < deadline) {
            Thread.sleep(25);
            records = records();
        }
        return records;
    }

    String field(MvcResult result, String name) throws Exception {
        return json.readTree(result.getResponse().getContentAsString()).path(name).asText();
    }

    /** A field of an object in the response, e.g. the initial key's secret. */
    String field(MvcResult result, String object, String name) throws Exception {
        return json.readTree(result.getResponse().getContentAsString()).path(object).path(name).asText();
    }
}
