package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * US-SA-01 through the workspace's service account endpoints ({@code listServiceAccounts},
 * {@code applyServiceAccount}, {@code withdrawApplication}, the {@code issueApiKey} refusal) and the admin console's
 * {@code GET /enterprise-api/service-accounts}. Real MySQL, fixtures.md data.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class ServiceAccountsTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    AccessFixtures fixtures;

    String liNa;
    String supportAgentId;
    String ciRegressionId;
    String ragSearchId;

    @BeforeEach
    void seed() {
        // One Spring context shares the schema: start every case from fixtures.md as written.
        jdbc.update("DELETE FROM service_account_api_key");
        jdbc.update("DELETE FROM service_account");
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
        liNa = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
        supportAgentId = serviceAccount(RD, "support-agent-prod", "read", "客服 Agent 线上服务运行时读取提示词",
                "ACTIVE", "li.na", "2026-11-10 09:00:00");
        apiKey(supportAgentId, "opik_sa_7f3a", "2026-12-06 10:15:00");
        ciRegressionId = serviceAccount(RD, "ci-regression-eval", "write", "CI 流水线跑回归评测，写入实验结果",
                "ACTIVE", "li.na", "2026-11-15 09:00:00");
        apiKey(ciRegressionId, "opik_sa_c91e", "2026-12-05 08:00:00");
        apiKey(ciRegressionId, "opik_sa_02bd", null);
        String onlineAssistantId = serviceAccount(CS, "online-assistant-feedback", "write",
                "在线助手把用户的点赞 / 点踩回写为反馈分数", "ACTIVE", "zhou.ting", "2026-11-18 09:00:00");
        apiKey(onlineAssistantId, "opik_sa_55a0", null);
        ragSearchId = serviceAccount(RD, "rag-search-prompts", "read", "搜索服务运行时从提示词库读取提示词",
                "PENDING_APPROVAL", "li.na", "2026-12-01 09:00:00");
    }

    @Test
    void ac1AManagerSeesTheWorkspacesServiceAccountsWithEveryColumn() throws Exception {
        list(liNa, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(supportAgentId))
                .andExpect(jsonPath("$[0].name").value("support-agent-prod"))
                .andExpect(jsonPath("$[0].workspaceName").value(RD))
                .andExpect(jsonPath("$[0].roleId").value("read"))
                .andExpect(jsonPath("$[0].roleName").value("Read"))
                .andExpect(jsonPath("$[0].purpose").value("客服 Agent 线上服务运行时读取提示词"))
                .andExpect(jsonPath("$[0].keyCount").value(1))
                .andExpect(jsonPath("$[0].lastUsedAt").value("2026-12-06T10:15:00Z"))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$[0].requestedByAccount").value("li.na"))
                .andExpect(jsonPath("$[0].requestedByName").value("李娜"))
                .andExpect(jsonPath("$[1].name").value("ci-regression-eval"))
                .andExpect(jsonPath("$[1].roleName").value("Write"))
                .andExpect(jsonPath("$[1].keyCount").value(2))
                .andExpect(jsonPath("$[1].lastUsedAt").value("2026-12-05T08:00:00Z"))
                .andExpect(jsonPath("$[2].id").value(ragSearchId))
                .andExpect(jsonPath("$[2].name").value("rag-search-prompts"))
                .andExpect(jsonPath("$[2].keyCount").value(0))
                .andExpect(jsonPath("$[2].lastUsedAt").doesNotExist())
                .andExpect(jsonPath("$[2].status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$[2].requestedByName").value("李娜"));
    }

    private String serviceAccount(String workspace, String name, String roleId, String purpose, String status,
            String requestedBy, String createdAt) {
        String id = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO service_account (id, workspace_id, name, role_id, purpose, status, requested_by,"
                + " created_at) SELECT ?, id, ?, ?, ?, ?, ?, ? FROM workspace WHERE name = ?",
                id, name, roleId, purpose, status, requestedBy, createdAt, workspace);
        return id;
    }

    private void apiKey(String serviceAccountId, String prefix, String lastUsedAt) {
        jdbc.update("INSERT INTO service_account_api_key (id, service_account_id, prefix, secret_hash, created_at,"
                + " last_used_at) VALUES (?, ?, ?, SHA2(?, 256), '2026-11-20 09:00:00', ?)",
                UUID.randomUUID().toString(), serviceAccountId, prefix, prefix + "-secret", lastUsedAt);
    }

    private Snapshot snapshot() {
        return new Snapshot(
                jdbc.queryForList("SELECT id, workspace_id, name, role_id, purpose, status, requested_by"
                        + " FROM service_account ORDER BY id"),
                jdbc.queryForList("SELECT id, service_account_id, prefix FROM service_account_api_key ORDER BY id"));
    }

    private record Snapshot(List<Map<String, Object>> serviceAccounts, List<Map<String, Object>> keys) {
    }

    ResultActions list(String sessionToken, String workspace) throws Exception {
        return mockMvc.perform(get("/enterprise-api/workspaces/{name}/service-accounts", workspace)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }
}
