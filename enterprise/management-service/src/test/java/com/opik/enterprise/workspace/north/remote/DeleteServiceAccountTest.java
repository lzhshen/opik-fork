package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.pl.ServiceAccountDeleted;
import jakarta.servlet.http.Cookie;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * US-SA-05 {@code deleteServiceAccount}: from access management ({@code POST
 * /enterprise-api/workspaces/{workspaceName}/service-accounts/{id}/delete}) and from the admin console ({@code POST
 * /enterprise-api/service-accounts/{id}/delete}); its keys are then refused by Opik's callback ({@code POST
 * /opik/auth}). The service accounts and keys are made through the real endpoints; real MySQL, fixtures.md data.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
@RecordApplicationEvents
class DeleteServiceAccountTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String OTLP_TRACES = "/v1/private/otel/v1/traces";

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
    String zhangWei;
    String zhouTing;
    String ciRegressionId;
    List<String> ciRegressionKeys;
    String supportAgentId;
    String supportAgentKey;
    String onlineAssistantId;
    String onlineAssistantKey;
    String ragSearchId;

    @BeforeEach
    void seed() throws Exception {
        // One Spring context shares the schema: start every case from fixtures.md as written.
        jdbc.update("DELETE FROM service_account_api_key");
        jdbc.update("DELETE FROM service_account");
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
        liNa = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
        zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        zhouTing = fixtures.signIn("zhou.ting", "周婷", "客服部");
        JsonNode support = createInEffect(RD, "support-agent-prod", "Read", "客服 Agent 线上服务运行时读取提示词");
        supportAgentId = support.get("id").asText();
        supportAgentKey = support.get("initialKey").get("secret").asText();
        JsonNode ci = createInEffect(RD, "ci-regression-eval", "Write", "CI 流水线跑回归评测，写入实验结果");
        ciRegressionId = ci.get("id").asText();
        ciRegressionKeys = List.of(ci.get("initialKey").get("secret").asText(),
                body(mockMvc.perform(post("/enterprise-api/workspaces/{name}/service-accounts/{id}/keys", RD,
                        ciRegressionId).cookie(new Cookie("sessionToken", liNa))).andExpect(status().isCreated()))
                        .get("secret").asText());
        JsonNode online = createInEffect(CS, "online-assistant-feedback", "Write",
                "在线助手把用户的点赞 / 点踩回写为反馈分数");
        onlineAssistantId = online.get("id").asText();
        onlineAssistantKey = online.get("initialKey").get("secret").asText();
        ragSearchId = body(apply(liNa, RD, "rag-search-prompts", "Read", "搜索服务运行时从提示词库读取提示词")
                .andExpect(status().isCreated())).get("id").asText();
        events.clear();
    }

    @AfterEach
    void cleanServiceAccounts() {
        // Other workspace tests share this schema and delete from workspace without knowing about service_account.
        jdbc.update("DELETE FROM service_account_api_key");
        jdbc.update("DELETE FROM service_account");
    }

    @Test
    void ac2AfterTheManagerDeletesItEveryOneOfItsKeysIsRefusedOnTheNextCall() throws Exception {
        for (String key : ciRegressionKeys) {
            allowedAs(callback(key, RD, OTLP_TRACES), "ci-regression-eval");
        }

        deleteInWorkspace(liNa, RD, ciRegressionId).andExpect(status().isNoContent());

        list(liNa, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'ci-regression-eval')]").isEmpty())
                .andExpect(jsonPath("$[?(@.name == 'support-agent-prod')]").isNotEmpty());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM service_account WHERE id = ?", Integer.class,
                ciRegressionId)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM service_account_api_key WHERE service_account_id = ?",
                Integer.class, ciRegressionId)).isZero();
        for (String key : ciRegressionKeys) {
            refused(callback(key, RD, OTLP_TRACES));
        }
        allowedAs(callback(supportAgentKey, RD, "/v1/private/any", "prompt_view"), "support-agent-prod");
        assertThat(events.stream(ServiceAccountDeleted.class)).singleElement().satisfies(deleted -> {
            assertThat(deleted.serviceAccountId()).isEqualTo(ciRegressionId);
            assertThat(deleted.serviceAccountName()).isEqualTo("ci-regression-eval");
            assertThat(deleted.workspaceId()).isEqualTo(fixtures.workspaceId(RD));
            assertThat(deleted.workspaceName()).isEqualTo(RD);
            assertThat(deleted.operatorAccount()).isEqualTo("li.na");
            assertThat(deleted.occurredAt()).isNotNull();
        });
    }

    @Test
    void ac4AnApplicationWaitingForApprovalCannotBeDeletedAndNothingChanges() throws Exception {
        Snapshot before = snapshot();

        deleteInWorkspace(liNa, RD, ragSearchId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SERVICE_ACCOUNT_NOT_ACTIVE"));
        deleteFromAdminConsole(zhangWei, ragSearchId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SERVICE_ACCOUNT_NOT_ACTIVE"));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(ServiceAccountDeleted.class)).isEmpty();
    }

    @Test
    void anUnknownServiceAccountOrOneOfAnotherWorkspaceIsNotFoundAndNothingChanges() throws Exception {
        Snapshot before = snapshot();

        deleteInWorkspace(liNa, RD, "no-such-service-account")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SERVICE_ACCOUNT_NOT_FOUND"));
        deleteInWorkspace(zhouTing, CS, ciRegressionId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SERVICE_ACCOUNT_NOT_FOUND"));
        deleteFromAdminConsole(zhangWei, "no-such-service-account")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SERVICE_ACCOUNT_NOT_FOUND"));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(ServiceAccountDeleted.class)).isEmpty();
    }

    @Test
    void ac6AfterDeletionTheSameNameCanBeAppliedForAgainWithNoKey() throws Exception {
        deleteInWorkspace(liNa, RD, ciRegressionId).andExpect(status().isNoContent());

        apply(liNa, RD, "ci-regression-eval", "Write", "CI 流水线跑回归评测，写入实验结果")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("ci-regression-eval"))
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.keyCount").value(0));

        list(liNa, RD).andExpect(jsonPath("$[?(@.name == 'ci-regression-eval')].keyCount").value(0));
        for (String key : ciRegressionKeys) {
            refused(callback(key, RD, OTLP_TRACES));
        }
    }

    @Test
    void ac5ThePlatformAdminDeletesFromTheAdminConsoleAndTheWorkspaceManagerNoLongerSeesIt() throws Exception {
        allowedAs(callback(onlineAssistantKey, CS, OTLP_TRACES), "online-assistant-feedback");

        deleteFromAdminConsole(zhangWei, onlineAssistantId).andExpect(status().isNoContent());

        allServiceAccounts(zhangWei)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'online-assistant-feedback')]").isEmpty())
                .andExpect(jsonPath("$[?(@.name == 'ci-regression-eval')]").isNotEmpty());
        list(zhouTing, CS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'online-assistant-feedback')]").isEmpty());
        refused(callback(onlineAssistantKey, CS, OTLP_TRACES));
        assertThat(events.stream(ServiceAccountDeleted.class)).singleElement().satisfies(deleted -> {
            assertThat(deleted.serviceAccountName()).isEqualTo("online-assistant-feedback");
            assertThat(deleted.workspaceName()).isEqualTo(CS);
            assertThat(deleted.operatorAccount()).isEqualTo("zhang.wei");
        });
    }

    @Test
    void ac7ThePlatformAdminMayAlsoDeleteFromTheWorkspacesAccessManagement() throws Exception {
        deleteInWorkspace(zhangWei, RD, supportAgentId).andExpect(status().isNoContent());

        refused(callback(supportAgentKey, RD, "/v1/private/any", "prompt_view"));
        assertThat(events.stream(ServiceAccountDeleted.class)).singleElement()
                .satisfies(deleted -> assertThat(deleted.operatorAccount()).isEqualTo("zhang.wei"));
    }

    @Test
    void ac7NonManagersAndOutsidersAreRefusedWith403AndTheKeyStillWorks() throws Exception {
        String wangLei = fixtures.signIn("wang.lei", "王磊", "研发 · Agent 组");
        String liuYang = fixtures.signIn("liu.yang", "刘洋", "产品部");
        Snapshot before = snapshot();

        for (String refused : List.of(wangLei, liuYang, zhouTing)) {
            deleteInWorkspace(refused, RD, supportAgentId).andExpect(status().isForbidden());
            deleteFromAdminConsole(refused, supportAgentId).andExpect(status().isForbidden());
        }
        deleteFromAdminConsole(liNa, supportAgentId).andExpect(status().isForbidden());

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(ServiceAccountDeleted.class)).isEmpty();
        allowedAs(callback(supportAgentKey, RD, "/v1/private/any", "prompt_view"), "support-agent-prod");
    }

    @Test
    void ac7WithoutALiveSessionDeletionAnswers401AndTheKeyStillWorks() throws Exception {
        String signedOut = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
        identity.signOut(signedOut);
        Snapshot before = snapshot();

        mockMvc.perform(post("/enterprise-api/workspaces/{name}/service-accounts/{id}/delete", RD, supportAgentId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/enterprise-api/service-accounts/{id}/delete", supportAgentId))
                .andExpect(status().isUnauthorized());
        for (String session : List.of("not-a-session", signedOut)) {
            deleteInWorkspace(session, RD, supportAgentId).andExpect(status().isUnauthorized());
            deleteFromAdminConsole(session, supportAgentId).andExpect(status().isUnauthorized());
        }

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(ServiceAccountDeleted.class)).isEmpty();
        allowedAs(callback(supportAgentKey, RD, "/v1/private/any", "prompt_view"), "support-agent-prod");
    }

    @Test
    void ac7InAnArchivedWorkspaceTheManagerCannotDelete() throws Exception {
        fixtures.setStatus(RD, "ARCHIVED");
        Snapshot before = snapshot();

        deleteInWorkspace(liNa, RD, supportAgentId).andExpect(status().isForbidden());

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(ServiceAccountDeleted.class)).isEmpty();
    }

    private Snapshot snapshot() {
        return new Snapshot(
                jdbc.queryForList("SELECT id, workspace_id, name, role_id, purpose, status, requested_by"
                        + " FROM service_account ORDER BY id"),
                jdbc.queryForList("SELECT id, service_account_id, prefix, secret_hash"
                        + " FROM service_account_api_key ORDER BY id"));
    }

    private record Snapshot(List<Map<String, Object>> serviceAccounts, List<Map<String, Object>> keys) {
    }

    private void allowedAs(ResultActions result, String account) throws Exception {
        result.andExpect(status().isOk()).andExpect(jsonPath("$.user").value(account));
    }

    private void refused(ResultActions result) throws Exception {
        int code = result.andReturn().getResponse().getStatus();
        assertThat(code).isIn(401, 403);
        result.andExpect(jsonPath("$.user").doesNotExist());
    }

    private ResultActions callback(String key, String workspaceName, String path, String... permissions)
            throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("workspaceName", workspaceName);
        body.put("path", path);
        if (permissions.length > 0) {
            body.put("requiredPermissions", List.of(permissions));
        }
        return mockMvc.perform(post("/opik/auth").contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(body)).header(HttpHeaders.AUTHORIZATION, key));
    }

    ResultActions deleteInWorkspace(String sessionToken, String workspace, String id) throws Exception {
        return mockMvc.perform(post("/enterprise-api/workspaces/{name}/service-accounts/{id}/delete", workspace, id)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions deleteFromAdminConsole(String sessionToken, String id) throws Exception {
        return mockMvc.perform(post("/enterprise-api/service-accounts/{id}/delete", id)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions list(String sessionToken, String workspace) throws Exception {
        return mockMvc.perform(get("/enterprise-api/workspaces/{name}/service-accounts", workspace)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions allServiceAccounts(String sessionToken) throws Exception {
        return mockMvc.perform(get("/enterprise-api/service-accounts")
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions apply(String sessionToken, String workspace, String name, String role, String purpose)
            throws Exception {
        return mockMvc.perform(post("/enterprise-api/workspaces/{name}/service-accounts", workspace)
                .cookie(new Cookie("sessionToken", sessionToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(Map.of("name", name, "role", role, "purpose", purpose))));
    }

    private JsonNode createInEffect(String workspace, String name, String role, String purpose) throws Exception {
        return body(apply(zhangWei, workspace, name, role, purpose).andExpect(status().isCreated()));
    }

    private static JsonNode body(ResultActions result) throws Exception {
        return JSON.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
