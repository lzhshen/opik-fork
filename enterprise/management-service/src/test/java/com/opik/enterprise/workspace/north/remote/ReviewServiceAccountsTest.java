package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.pl.ServiceAccountApproved;
import com.opik.enterprise.workspace.pl.ServiceAccountRejected;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-SA-02: the platform admin reviews service account applications through {@code GET
 * /enterprise-api/service-accounts}, {@code POST .../{id}/approve} and {@code POST .../{id}/reject}. Real MySQL,
 * fixtures.md data.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
@RecordApplicationEvents
class ReviewServiceAccountsTest {

    private static final String RAG_SEARCH_PURPOSE = "搜索服务运行时从提示词库读取提示词";

    @Autowired
    ApplicationEvents events;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    AccessFixtures fixtures;

    String zhangWei;
    String liNa;
    String supportAgentId;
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
        zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        liNa = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
        supportAgentId = serviceAccount(RD, "support-agent-prod", "read", "客服 Agent 线上服务运行时读取提示词",
                "ACTIVE", "li.na", "2026-11-10 09:00:00");
        apiKey(supportAgentId, "opik_sa_7f3a");
        String ciRegressionId = serviceAccount(RD, "ci-regression-eval", "write", "CI 流水线跑回归评测，写入实验结果",
                "ACTIVE", "li.na", "2026-11-15 09:00:00");
        apiKey(ciRegressionId, "opik_sa_c91e");
        apiKey(ciRegressionId, "opik_sa_02bd");
        String onlineAssistantId = serviceAccount(CS, "online-assistant-feedback", "write",
                "在线助手把用户的点赞 / 点踩回写为反馈分数", "ACTIVE", "zhou.ting", "2026-11-18 09:00:00");
        apiKey(onlineAssistantId, "opik_sa_55a0");
        ragSearchId = serviceAccount(RD, "rag-search-prompts", "read", RAG_SEARCH_PURPOSE, "PENDING_APPROVAL",
                "li.na", "2026-12-01 09:00:00");
    }

    @AfterEach
    void cleanServiceAccounts() {
        // Other workspace tests share this schema and delete from workspace without knowing about service_account.
        jdbc.update("DELETE FROM service_account_api_key");
        jdbc.update("DELETE FROM service_account");
    }

    @Test
    void ac1ThePlatformAdminSeesEveryServiceAccountWithItsWorkspaceThePendingOneFirst() throws Exception {
        allServiceAccounts(zhangWei)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].id").value(ragSearchId))
                .andExpect(jsonPath("$[0].name").value("rag-search-prompts"))
                .andExpect(jsonPath("$[0].status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$[0].workspaceName").value(RD))
                .andExpect(jsonPath("$[0].roleName").value("Read"))
                .andExpect(jsonPath("$[0].purpose").value(RAG_SEARCH_PURPOSE))
                .andExpect(jsonPath("$[0].requestedByAccount").value("li.na"))
                .andExpect(jsonPath("$[0].requestedByName").value("李娜"))
                .andExpect(jsonPath("$[1].name").value("support-agent-prod"))
                .andExpect(jsonPath("$[1].workspaceName").value(RD))
                .andExpect(jsonPath("$[1].status").value("ACTIVE"))
                .andExpect(jsonPath("$[2].name").value("ci-regression-eval"))
                .andExpect(jsonPath("$[2].workspaceName").value(RD))
                .andExpect(jsonPath("$[2].status").value("ACTIVE"))
                .andExpect(jsonPath("$[3].name").value("online-assistant-feedback"))
                .andExpect(jsonPath("$[3].workspaceName").value(CS))
                .andExpect(jsonPath("$[3].status").value("ACTIVE"));
    }

    @Test
    void ac3ApprovingPutsTheApplicationInEffectWithNoKeyForTheAdminAndTheRequester() throws Exception {
        approve(zhangWei, ragSearchId, "{\"comment\":\"用途明确，只读够用\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ragSearchId))
                .andExpect(jsonPath("$.name").value("rag-search-prompts"))
                .andExpect(jsonPath("$.workspaceName").value(RD))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.keyCount").value(0))
                .andExpect(jsonPath("$.requestedByName").value("李娜"));

        assertThat(statusOf(ragSearchId)).isEqualTo("ACTIVE");
        allServiceAccounts(zhangWei)
                .andExpect(jsonPath("$[?(@.name == 'rag-search-prompts')].status").value("ACTIVE"))
                .andExpect(jsonPath("$[?(@.status == 'PENDING_APPROVAL')]").isEmpty());
        list(liNa, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'rag-search-prompts')].status").value("ACTIVE"));
        assertThat(events.stream(ServiceAccountApproved.class)).singleElement().satisfies(approved -> {
            assertThat(approved.serviceAccountId()).isEqualTo(ragSearchId);
            assertThat(approved.serviceAccountName()).isEqualTo("rag-search-prompts");
            assertThat(approved.workspaceName()).isEqualTo(RD);
            assertThat(approved.roleName()).isEqualTo("Read");
            assertThat(approved.requestedBy()).isEqualTo("li.na");
            assertThat(approved.comment()).isEqualTo("用途明确，只读够用");
            assertThat(approved.operatorAccount()).isEqualTo("zhang.wei");
        });
    }

    @Test
    void ac4RejectingForgetsTheApplicationForBothSidesAndKeepsTheCommentInTheEvent() throws Exception {
        reject(zhangWei, ragSearchId, "{\"comment\":\"请说明是线上还是调试用\"}")
                .andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM service_account WHERE id = ?", Integer.class,
                ragSearchId)).isZero();
        allServiceAccounts(zhangWei)
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[?(@.name == 'rag-search-prompts')]").isEmpty());
        list(liNa, RD)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.name == 'rag-search-prompts')]").isEmpty());
        assertThat(events.stream(ServiceAccountRejected.class)).singleElement().satisfies(rejected -> {
            assertThat(rejected.serviceAccountId()).isEqualTo(ragSearchId);
            assertThat(rejected.serviceAccountName()).isEqualTo("rag-search-prompts");
            assertThat(rejected.workspaceName()).isEqualTo(RD);
            assertThat(rejected.requestedBy()).isEqualTo("li.na");
            assertThat(rejected.comment()).isEqualTo("请说明是线上还是调试用");
            assertThat(rejected.operatorAccount()).isEqualTo("zhang.wei");
        });
    }

    private String statusOf(String serviceAccountId) {
        return jdbc.queryForObject("SELECT status FROM service_account WHERE id = ?", String.class,
                serviceAccountId);
    }

    private String serviceAccount(String workspace, String name, String roleId, String purpose, String status,
            String requestedBy, String createdAt) {
        String id = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO service_account (id, workspace_id, name, role_id, purpose, status, requested_by,"
                + " created_at) SELECT ?, id, ?, ?, ?, ?, ?, ? FROM workspace WHERE name = ?",
                id, name, roleId, purpose, status, requestedBy, createdAt, workspace);
        return id;
    }

    private void apiKey(String serviceAccountId, String prefix) {
        jdbc.update("INSERT INTO service_account_api_key (id, service_account_id, prefix, secret_hash, created_at)"
                + " VALUES (?, ?, ?, SHA2(?, 256), '2026-11-20 09:00:00')",
                UUID.randomUUID().toString(), serviceAccountId, prefix, prefix + "-secret");
    }

    ResultActions approve(String sessionToken, String id, String body) throws Exception {
        return mockMvc.perform(withBody(post("/enterprise-api/service-accounts/{id}/approve", id), body)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions reject(String sessionToken, String id, String body) throws Exception {
        return mockMvc.perform(withBody(post("/enterprise-api/service-accounts/{id}/reject", id), body)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    private static MockHttpServletRequestBuilder withBody(MockHttpServletRequestBuilder request, String body) {
        return body == null ? request : request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    ResultActions allServiceAccounts(String sessionToken) throws Exception {
        return mockMvc.perform(get("/enterprise-api/service-accounts")
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions list(String sessionToken, String workspace) throws Exception {
        return mockMvc.perform(get("/enterprise-api/workspaces/{name}/service-accounts", workspace)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }
}
