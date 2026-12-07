package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.pl.ServiceAccountRequested;
import com.opik.enterprise.workspace.pl.ServiceAccountWithdrawn;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

/**
 * US-SA-01 through the workspace's service account endpoints ({@code listServiceAccounts},
 * {@code applyServiceAccount}, {@code withdrawApplication}, the {@code issueApiKey} refusal) and the admin console's
 * {@code GET /enterprise-api/service-accounts}. Real MySQL, fixtures.md data.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
@RecordApplicationEvents
class ServiceAccountsTest {

    @Autowired
    ApplicationEvents events;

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

    @AfterEach
    void cleanServiceAccounts() {
        // Other workspace tests share this schema and delete from workspace without knowing about service_account.
        jdbc.update("DELETE FROM service_account_api_key");
        jdbc.update("DELETE FROM service_account");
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

    @Test
    void ac2AnApplicationWaitsForApprovalWithNoKeyAndIsAnnounced() throws Exception {
        apply(liNa, RD, "search-eval-ci", "Write", "搜索组流水线写入评测结果")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("search-eval-ci"))
                .andExpect(jsonPath("$.workspaceName").value(RD))
                .andExpect(jsonPath("$.roleName").value("Write"))
                .andExpect(jsonPath("$.purpose").value("搜索组流水线写入评测结果"))
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.keyCount").value(0))
                .andExpect(jsonPath("$.requestedByAccount").value("li.na"))
                .andExpect(jsonPath("$.requestedByName").value("李娜"));

        assertThat(jdbc.queryForMap("SELECT s.role_id, s.status, s.requested_by FROM service_account s"
                + " JOIN workspace w ON w.id = s.workspace_id WHERE w.name = ? AND s.name = 'search-eval-ci'", RD))
                .containsEntry("role_id", "write")
                .containsEntry("status", "PENDING_APPROVAL")
                .containsEntry("requested_by", "li.na");
        list(liNa, RD)
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[3].name").value("search-eval-ci"))
                .andExpect(jsonPath("$[3].status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$[3].keyCount").value(0))
                .andExpect(jsonPath("$[3].requestedByName").value("李娜"));
        assertThat(events.stream(ServiceAccountRequested.class)).singleElement().satisfies(requested -> {
            assertThat(requested.serviceAccountName()).isEqualTo("search-eval-ci");
            assertThat(requested.workspaceName()).isEqualTo(RD);
            assertThat(requested.roleName()).isEqualTo("Write");
            assertThat(requested.purpose()).isEqualTo("搜索组流水线写入评测结果");
            assertThat(requested.operatorAccount()).isEqualTo("li.na");
        });
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', nullValues = "NULL", value = {
            "blank name       | ''                 | 搜索组流水线写入评测结果 | 400 | SERVICE_ACCOUNT_NAME_REQUIRED",
            "no name          | NULL               | 搜索组流水线写入评测结果 | 400 | SERVICE_ACCOUNT_NAME_REQUIRED",
            "blank purpose    | search-eval-ci     | '  '                     | 400 | SERVICE_ACCOUNT_PURPOSE_REQUIRED",
            "no purpose       | search-eval-ci     | NULL                     | 400 | SERVICE_ACCOUNT_PURPOSE_REQUIRED",
            "same name        | support-agent-prod | 搜索组流水线写入评测结果 | 409 | SERVICE_ACCOUNT_NAME_TAKEN",
            "same name padded | ' support-agent-prod ' | 搜索组流水线写入评测结果 | 409 | SERVICE_ACCOUNT_NAME_TAKEN"})
    void ac3AnIncompleteOrDuplicateApplicationIsRefusedAndNothingIsAdded(String situation, String name,
            String purpose, int status, String code) throws Exception {
        Snapshot before = snapshot();

        apply(liNa, RD, name, "Write", purpose)
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.code").value(code));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(ServiceAccountRequested.class)).isEmpty();
    }

    @Test
    void ac3TheSameNameIsAllowedInAnotherWorkspace() throws Exception {
        String zhouTing = fixtures.signIn("zhou.ting", "周婷", "客服部");

        apply(zhouTing, CS, "support-agent-prod", "Read", "客服机器人运行时读取提示词")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.workspaceName").value(CS))
                .andExpect(jsonPath("$.name").value("support-agent-prod"));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM service_account WHERE name = 'support-agent-prod'",
                Integer.class)).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Manage", "manage", "Annotate", "评测员", "custom"})
    void ac4OnlyReadOrWriteMayBeAskedFor(String role) throws Exception {
        Snapshot before = snapshot();

        apply(liNa, RD, "search-eval-ci", role, "搜索组流水线写入评测结果")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SERVICE_ACCOUNT_ROLE_NOT_ALLOWED"));

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void ac4ReadIsGivenWhenNoRoleIsAskedFor() throws Exception {
        apply(liNa, RD, "search-eval-ci", null, "搜索组流水线写入评测结果")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roleId").value("read"))
                .andExpect(jsonPath("$.roleName").value("Read"));
    }

    @Test
    void ac5APendingApplicationIsWithdrawnAndGoneForTheManagerAndThePlatformAdmin() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        allServiceAccounts(zhangWei)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'rag-search-prompts')]").isNotEmpty());

        withdraw(liNa, RD, ragSearchId).andExpect(status().isNoContent());

        list(liNa, RD)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.name == 'rag-search-prompts')]").isEmpty());
        allServiceAccounts(zhangWei)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[?(@.name == 'rag-search-prompts')]").isEmpty());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM service_account WHERE id = ?", Integer.class,
                ragSearchId)).isZero();
        assertThat(events.stream(ServiceAccountWithdrawn.class)).singleElement().satisfies(withdrawn -> {
            assertThat(withdrawn.serviceAccountName()).isEqualTo("rag-search-prompts");
            assertThat(withdrawn.workspaceName()).isEqualTo(RD);
            assertThat(withdrawn.operatorAccount()).isEqualTo("li.na");
        });
    }

    @Test
    void ac5ThePlatformAdminSeesEveryServiceAccountPendingFirst() throws Exception {
        allServiceAccounts(fixtures.signIn("zhang.wei", "张伟", "AI 平台部"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].name").value("rag-search-prompts"))
                .andExpect(jsonPath("$[0].status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$[?(@.name == 'online-assistant-feedback')].workspaceName").value(CS));
    }

    @Test
    void ac5AServiceAccountInEffectCannotBeWithdrawn() throws Exception {
        Snapshot before = snapshot();

        withdraw(liNa, RD, supportAgentId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SERVICE_ACCOUNT_NOT_PENDING"));
        withdraw(liNa, RD, "no-such-service-account").andExpect(status().isNotFound());
        withdraw(fixtures.signIn("zhou.ting", "周婷", "客服部"), CS, ragSearchId).andExpect(status().isNotFound());

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(ServiceAccountWithdrawn.class)).isEmpty();
    }

    @Test
    void ac6APendingServiceAccountGetsNoKeyWhenAskedDirectly() throws Exception {
        Snapshot before = snapshot();

        issueKey(liNa, RD, ragSearchId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SERVICE_ACCOUNT_NOT_ACTIVE"));

        assertThat(snapshot()).isEqualTo(before);
        list(liNa, RD).andExpect(jsonPath("$[?(@.name == 'rag-search-prompts')].keyCount").value(0));
    }

    @Test
    void ac7NonManagersOutsidersAndArchivedWorkspacesAreRefusedWith403AndNothingChanges() throws Exception {
        String wangLei = fixtures.signIn("wang.lei", "王磊", "研发 · Agent 组");
        String liuYang = fixtures.signIn("liu.yang", "刘洋", "产品部");
        String zhouTing = fixtures.signIn("zhou.ting", "周婷", "客服部");
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        Snapshot before = snapshot();

        for (String refused : List.of(wangLei, liuYang, zhouTing)) {
            expectForbidden(list(refused, RD));
            expectForbidden(apply(refused, RD, "search-eval-ci", "Write", "搜索组流水线写入评测结果"));
            expectForbidden(withdraw(refused, RD, ragSearchId));
            expectForbidden(issueKey(refused, RD, ragSearchId));
        }
        fixtures.setStatus(RD, "ARCHIVED");
        for (String manager : List.of(liNa, zhangWei)) {
            expectForbidden(list(manager, RD));
            expectForbidden(apply(manager, RD, "search-eval-ci", "Write", "搜索组流水线写入评测结果"));
            expectForbidden(withdraw(manager, RD, ragSearchId));
            expectForbidden(issueKey(manager, RD, ragSearchId));
        }
        expectForbidden(allServiceAccounts(liNa));
        expectForbidden(allServiceAccounts(wangLei));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(ServiceAccountRequested.class)).isEmpty();
        assertThat(events.stream(ServiceAccountWithdrawn.class)).isEmpty();
    }

    @Test
    void ac7AManagerAndThePlatformAdminAreLetIn() throws Exception {
        list(liNa, RD).andExpect(status().isOk());
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        list(zhangWei, RD).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
        allServiceAccounts(zhangWei).andExpect(status().isOk());
    }

    @Test
    void ac7WithoutALiveSessionEveryEndpointAnswers401AndNothingChanges() throws Exception {
        String signedOut = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
        identity.signOut(signedOut);
        Snapshot before = snapshot();

        expectUnauthenticated(mockMvc.perform(get("/enterprise-api/workspaces/{name}/service-accounts", RD)));
        expectUnauthenticated(mockMvc.perform(get("/enterprise-api/service-accounts")));
        for (String session : List.of("not-a-session", signedOut)) {
            expectUnauthenticated(list(session, RD));
            expectUnauthenticated(apply(session, RD, "search-eval-ci", "Write", "搜索组流水线写入评测结果"));
            expectUnauthenticated(withdraw(session, RD, ragSearchId));
            expectUnauthenticated(issueKey(session, RD, ragSearchId));
            expectUnauthenticated(allServiceAccounts(session));
        }

        assertThat(snapshot()).isEqualTo(before);
    }

    private void expectForbidden(ResultActions result) throws Exception {
        result.andExpect(status().isForbidden())
                .andExpect(content().string(not(containsString("support-agent-prod"))))
                .andExpect(content().string(not(containsString("rag-search-prompts"))));
    }

    private void expectUnauthenticated(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(content().string(not(containsString("support-agent-prod"))));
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

    ResultActions apply(String sessionToken, String workspace, String name, String role, String purpose)
            throws Exception {
        String body = "{\"name\":" + quoted(name) + ",\"role\":" + quoted(role) + ",\"purpose\":" + quoted(purpose)
                + "}";
        return mockMvc.perform(post("/enterprise-api/workspaces/{name}/service-accounts", workspace)
                .cookie(new Cookie("sessionToken", sessionToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static String quoted(String text) {
        return text == null ? "null" : "\"" + text + "\"";
    }

    ResultActions withdraw(String sessionToken, String workspace, String id) throws Exception {
        return mockMvc.perform(delete("/enterprise-api/workspaces/{name}/service-accounts/{id}", workspace, id)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions issueKey(String sessionToken, String workspace, String id) throws Exception {
        return mockMvc.perform(post("/enterprise-api/workspaces/{name}/service-accounts/{id}/keys", workspace, id)
                .cookie(new Cookie("sessionToken", sessionToken)));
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
