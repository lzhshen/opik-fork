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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.pl.ApiKeyIssued;
import com.opik.enterprise.workspace.pl.ApiKeyRevoked;
import com.opik.enterprise.workspace.pl.ServiceAccountCreated;
import com.opik.enterprise.workspace.pl.ServiceAccountRequested;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
 * US-SA-03 through the service account key endpoints ({@code listApiKeys}, {@code issueApiKey},
 * {@code revokeApiKey}) and the platform admin's {@code createServiceAccount}. Real MySQL, fixtures.md data.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
@RecordApplicationEvents
class ApiKeysTest {

    private static final ObjectMapper JSON = new ObjectMapper();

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
    String onlineAssistantId;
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
        apiKey(supportAgentId, "opik_sa_7f3a", "2026-11-20 09:00:00", "2026-12-06 10:15:00");
        ciRegressionId = serviceAccount(RD, "ci-regression-eval", "write", "CI 流水线跑回归评测，写入实验结果",
                "ACTIVE", "li.na", "2026-11-15 09:00:00");
        apiKey(ciRegressionId, "opik_sa_c91e", "2026-11-16 09:00:00", "2026-12-05 08:00:00");
        apiKey(ciRegressionId, "opik_sa_02bd", "2026-11-17 09:00:00", null);
        onlineAssistantId = serviceAccount(CS, "online-assistant-feedback", "write",
                "在线助手把用户的点赞 / 点踩回写为反馈分数", "ACTIVE", "zhou.ting", "2026-11-18 09:00:00");
        apiKey(onlineAssistantId, "opik_sa_55a0", "2026-11-19 09:00:00", null);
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
    void ac1AManagerIssuesAKeyWhoseFullSecretIsAnsweredOnceAndOnlyItsDigestIsKept() throws Exception {
        JsonNode issued = body(issueKey(liNa, RD, supportAgentId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.createdAt").isNotEmpty()));
        String secret = issued.get("secret").asText();

        assertThat(secret).matches("opik_sa_[0-9a-f]{32}");
        assertThat(issued.get("prefix").asText()).isEqualTo(secret.substring(0, 12));
        assertThat(issued.has("secretHash")).isFalse();
        Map<String, Object> kept = jdbc.queryForMap("SELECT prefix, secret_hash, secret_hash = SHA2(?, 256) AS digest"
                + " FROM service_account_api_key WHERE id = ?", secret, issued.get("id").asText());
        assertThat(kept).containsEntry("prefix", secret.substring(0, 12)).containsEntry("digest", 1L);
        assertThat(kept.get("secret_hash").toString()).hasSize(64).doesNotContain(secret);
        assertThat(keyCount(supportAgentId)).isEqualTo(2);
        assertThat(events.stream(ApiKeyIssued.class)).singleElement().satisfies(event -> {
            assertThat(event.apiKeyId()).isEqualTo(issued.get("id").asText());
            assertThat(event.prefix()).isEqualTo(secret.substring(0, 12));
            assertThat(event.serviceAccountName()).isEqualTo("support-agent-prod");
            assertThat(event.workspaceName()).isEqualTo(RD);
            assertThat(event.operatorAccount()).isEqualTo("li.na");
            assertThat(event.toString()).doesNotContain(secret);
        });
    }

    @Test
    void ac2AfterwardsTheKeysListTellsOnlyPrefixAndTimesAndTheSecretCannotBeFetchedAgain() throws Exception {
        String secret = body(issueKey(liNa, RD, supportAgentId)).get("secret").asText();

        String listed = listKeys(liNa, RD, supportAgentId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].prefix").value("opik_sa_7f3a"))
                .andExpect(jsonPath("$[0].createdAt").value("2026-11-20T09:00:00Z"))
                .andExpect(jsonPath("$[0].lastUsedAt").value("2026-12-06T10:15:00Z"))
                .andExpect(jsonPath("$[1].id").isNotEmpty())
                .andExpect(jsonPath("$[1].prefix").value(secret.substring(0, 12)))
                .andExpect(jsonPath("$[1].createdAt").isNotEmpty())
                .andExpect(jsonPath("$[1].lastUsedAt").doesNotExist())
                .andExpect(jsonPath("$[*].secret").isEmpty())
                .andExpect(jsonPath("$[*].secretHash").isEmpty())
                .andReturn().getResponse().getContentAsString();

        assertThat(listed).doesNotContain(secret);
        assertThat(jdbc.queryForList("SELECT * FROM service_account_api_key").toString()).doesNotContain(secret);
        assertThat(list(liNa, RD).andReturn().getResponse().getContentAsString()).doesNotContain(secret);
    }

    @Test
    void ac3AServiceAccountWithTwoKeysGetsAThirdAndTheListCountsThree() throws Exception {
        listKeys(liNa, RD, ciRegressionId).andExpect(jsonPath("$.length()").value(2));

        issueKey(liNa, RD, ciRegressionId).andExpect(status().isCreated());

        listKeys(liNa, RD, ciRegressionId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].prefix").value("opik_sa_c91e"))
                .andExpect(jsonPath("$[1].prefix").value("opik_sa_02bd"));
        list(liNa, RD).andExpect(jsonPath("$[?(@.name == 'ci-regression-eval')].keyCount").value(3));
    }

    @Test
    void ac4DeletingTheKeyPrefixedC91eLeavesOneAndIsAnnounced() throws Exception {
        String c91e = keyIdOf("opik_sa_c91e");

        revokeKey(liNa, RD, ciRegressionId, c91e).andExpect(status().isNoContent());

        listKeys(liNa, RD, ciRegressionId)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].prefix").value("opik_sa_02bd"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM service_account_api_key WHERE id = ?", Integer.class,
                c91e)).isZero();
        list(liNa, RD).andExpect(jsonPath("$[?(@.name == 'ci-regression-eval')].keyCount").value(1));
        assertThat(events.stream(ApiKeyRevoked.class)).singleElement().satisfies(event -> {
            assertThat(event.apiKeyId()).isEqualTo(c91e);
            assertThat(event.prefix()).isEqualTo("opik_sa_c91e");
            assertThat(event.serviceAccountName()).isEqualTo("ci-regression-eval");
            assertThat(event.workspaceName()).isEqualTo(RD);
            assertThat(event.operatorAccount()).isEqualTo("li.na");
        });
    }

    @Test
    void ac4AKeyThatIsNotThereOrBelongsToAnotherServiceAccountIsNotFoundAndNothingIsDeleted() throws Exception {
        int before = jdbc.queryForObject("SELECT COUNT(*) FROM service_account_api_key", Integer.class);

        revokeKey(liNa, RD, ciRegressionId, "no-such-key")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("API_KEY_NOT_FOUND"));
        revokeKey(liNa, RD, supportAgentId, keyIdOf("opik_sa_c91e")).andExpect(status().isNotFound());
        revokeKey(liNa, RD, "no-such-service-account", keyIdOf("opik_sa_c91e"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SERVICE_ACCOUNT_NOT_FOUND"));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM service_account_api_key", Integer.class))
                .isEqualTo(before);
        assertThat(events.stream(ApiKeyRevoked.class)).isEmpty();
    }

    @Test
    void ac6ThePlatformAdminIssuesAKeyInCsChatbotAndZhouTingSeesTwo() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");

        issueKey(zhangWei, CS, onlineAssistantId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.secret").isNotEmpty());
        listKeys(zhangWei, CS, onlineAssistantId).andExpect(jsonPath("$.length()").value(2));

        list(fixtures.signIn("zhou.ting", "周婷", "客服部"), CS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'online-assistant-feedback')].keyCount").value(2));
        assertThat(events.stream(ApiKeyIssued.class)).singleElement()
                .satisfies(event -> assertThat(event.operatorAccount()).isEqualTo("zhang.wei"));
    }

    @Test
    void ac6ThePlatformAdminAlsoDeletesAKeyOfAnyWorkspace() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");

        revokeKey(zhangWei, CS, onlineAssistantId, keyIdOf("opik_sa_55a0")).andExpect(status().isNoContent());

        listKeys(zhangWei, CS, onlineAssistantId).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void ac7ThePlatformAdminCreatesAServiceAccountInEffectAtOnceWithItsFirstKey() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");

        JsonNode created = body(create(zhangWei, RD, "{\"name\":\"search-eval-ci\",\"role\":\"Write\","
                + "\"purpose\":\"搜索组流水线写入评测结果\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("search-eval-ci"))
                .andExpect(jsonPath("$.workspaceName").value(RD))
                .andExpect(jsonPath("$.roleName").value("Write"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.keyCount").value(1))
                .andExpect(jsonPath("$.initialKey.id").isNotEmpty())
                .andExpect(jsonPath("$.initialKey.createdAt").isNotEmpty()));
        String id = created.get("id").asText();
        String secret = created.get("initialKey").get("secret").asText();

        assertThat(secret).matches("opik_sa_[0-9a-f]{32}");
        assertThat(created.get("initialKey").get("prefix").asText()).isEqualTo(secret.substring(0, 12));
        assertThat(jdbc.queryForObject("SELECT status FROM service_account WHERE id = ?", String.class, id))
                .isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM service_account_api_key WHERE service_account_id = ?"
                + " AND secret_hash = SHA2(?, 256)", Integer.class, id, secret)).isEqualTo(1);
        listKeys(zhangWei, RD, id).andExpect(jsonPath("$.length()").value(1));
        assertThat(jdbc.queryForList("SELECT * FROM service_account_api_key").toString()).doesNotContain(secret);
        assertThat(events.stream(ServiceAccountCreated.class)).singleElement().satisfies(event -> {
            assertThat(event.serviceAccountId()).isEqualTo(id);
            assertThat(event.serviceAccountName()).isEqualTo("search-eval-ci");
            assertThat(event.workspaceName()).isEqualTo(RD);
            assertThat(event.roleName()).isEqualTo("Write");
            assertThat(event.purpose()).isEqualTo("搜索组流水线写入评测结果");
            assertThat(event.operatorAccount()).isEqualTo("zhang.wei");
        });
        assertThat(events.stream(ApiKeyIssued.class)).singleElement()
                .satisfies(event -> assertThat(event.serviceAccountId()).isEqualTo(id));
        assertThat(events.stream(ServiceAccountRequested.class)).isEmpty();
    }

    @Test
    void ac7AManagersRequestStillWaitsForApprovalWithNoKeyWhateverItAsksFor() throws Exception {
        create(liNa, RD, "{\"name\":\"search-eval-ci\",\"role\":\"Write\",\"purpose\":\"搜索组流水线写入评测结果\","
                + "\"status\":\"ACTIVE\",\"initialKey\":true}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.keyCount").value(0))
                .andExpect(jsonPath("$.initialKey").doesNotExist());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM service_account_api_key k JOIN service_account s"
                + " ON s.id = k.service_account_id WHERE s.name = 'search-eval-ci'", Integer.class)).isZero();
        assertThat(events.stream(ServiceAccountCreated.class)).isEmpty();
        assertThat(events.stream(ApiKeyIssued.class)).isEmpty();
    }

    @Test
    void ac7ThePlatformAdminsServiceAccountFollowsTheNameRulesAndAddsNothingWhenRefused() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        int accounts = jdbc.queryForObject("SELECT COUNT(*) FROM service_account", Integer.class);

        create(zhangWei, RD, "{\"name\":\"support-agent-prod\",\"role\":\"Write\",\"purpose\":\"重名\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SERVICE_ACCOUNT_NAME_TAKEN"));
        create(zhangWei, RD, "{\"name\":\"search-eval-ci\",\"role\":\"Manage\",\"purpose\":\"越权\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SERVICE_ACCOUNT_ROLE_NOT_ALLOWED"));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM service_account", Integer.class)).isEqualTo(accounts);
        assertThat(events.stream(ServiceAccountCreated.class)).isEmpty();
        assertThat(events.stream(ApiKeyIssued.class)).isEmpty();
    }

    @Test
    void ac8WangLeiAskingDirectlyForAKeyIsRefusedAndTheKeyCountStays() throws Exception {
        String wangLei = fixtures.signIn("wang.lei", "王磊", "研发 · Agent 组");
        Snapshot before = snapshot();

        issueKey(wangLei, RD, supportAgentId).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.secret").doesNotExist());

        assertThat(snapshot()).isEqualTo(before);
        assertThat(keyCount(supportAgentId)).isEqualTo(1);
        assertThat(events.stream(ApiKeyIssued.class)).isEmpty();
    }

    @Test
    void ac8NonManagersOutsidersAndArchivedWorkspacesCannotListIssueOrDeleteKeysAndNothingChanges()
            throws Exception {
        String wangLei = fixtures.signIn("wang.lei", "王磊", "研发 · Agent 组");
        String liuYang = fixtures.signIn("liu.yang", "刘洋", "产品部");
        String zhouTing = fixtures.signIn("zhou.ting", "周婷", "客服部");
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        String c91e = keyIdOf("opik_sa_c91e");
        Snapshot before = snapshot();

        for (String refused : List.of(wangLei, liuYang, zhouTing)) {
            listKeys(refused, RD, ciRegressionId).andExpect(status().isForbidden())
                    .andExpect(content().string(not(containsString("opik_sa_c91e"))));
            issueKey(refused, RD, ciRegressionId).andExpect(status().isForbidden());
            revokeKey(refused, RD, ciRegressionId, c91e).andExpect(status().isForbidden());
        }
        issueKey(liNa, CS, onlineAssistantId).andExpect(status().isForbidden());
        revokeKey(liNa, CS, onlineAssistantId, keyIdOf("opik_sa_55a0")).andExpect(status().isForbidden());
        fixtures.setStatus(RD, "ARCHIVED");
        for (String manager : List.of(liNa, zhangWei)) {
            listKeys(manager, RD, ciRegressionId).andExpect(status().isForbidden());
            issueKey(manager, RD, ciRegressionId).andExpect(status().isForbidden());
            revokeKey(manager, RD, ciRegressionId, c91e).andExpect(status().isForbidden());
            create(manager, RD, "{\"name\":\"search-eval-ci\",\"role\":\"Write\",\"purpose\":\"x\"}")
                    .andExpect(status().isForbidden());
        }

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(ApiKeyIssued.class)).isEmpty();
        assertThat(events.stream(ApiKeyRevoked.class)).isEmpty();
        assertThat(events.stream(ServiceAccountCreated.class)).isEmpty();
    }

    @Test
    void ac8APendingServiceAccountGetsNoKeyEvenFromThePlatformAdmin() throws Exception {
        Snapshot before = snapshot();

        issueKey(fixtures.signIn("zhang.wei", "张伟", "AI 平台部"), RD, ragSearchId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SERVICE_ACCOUNT_NOT_ACTIVE"));

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void ac8WithoutALiveSessionTheKeyEndpointsAnswer401AndNothingChanges() throws Exception {
        String signedOut = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
        identity.signOut(signedOut);
        String c91e = keyIdOf("opik_sa_c91e");
        Snapshot before = snapshot();

        mockMvc.perform(get("/enterprise-api/workspaces/{name}/service-accounts/{id}/keys", RD, ciRegressionId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/enterprise-api/workspaces/{name}/service-accounts/{id}/keys", RD, ciRegressionId))
                .andExpect(status().isUnauthorized());
        for (String session : List.of("not-a-session", signedOut)) {
            listKeys(session, RD, ciRegressionId).andExpect(status().isUnauthorized())
                    .andExpect(content().string(not(containsString("opik_sa_c91e"))));
            issueKey(session, RD, ciRegressionId).andExpect(status().isUnauthorized());
            revokeKey(session, RD, ciRegressionId, c91e).andExpect(status().isUnauthorized());
            create(session, RD, "{\"name\":\"search-eval-ci\",\"role\":\"Write\",\"purpose\":\"x\"}")
                    .andExpect(status().isUnauthorized());
        }

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(ApiKeyIssued.class)).isEmpty();
        assertThat(events.stream(ApiKeyRevoked.class)).isEmpty();
    }

    private Snapshot snapshot() {
        return new Snapshot(
                jdbc.queryForList("SELECT id, workspace_id, name, role_id, purpose, status, requested_by"
                        + " FROM service_account ORDER BY id"),
                jdbc.queryForList("SELECT id, service_account_id, prefix, secret_hash FROM service_account_api_key"
                        + " ORDER BY id"));
    }

    private record Snapshot(List<Map<String, Object>> serviceAccounts, List<Map<String, Object>> keys) {
    }

    private String keyIdOf(String prefix) {
        return jdbc.queryForObject("SELECT id FROM service_account_api_key WHERE prefix = ?", String.class, prefix);
    }

    private JsonNode body(ResultActions result) throws Exception {
        return JSON.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private int keyCount(String serviceAccountId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM service_account_api_key WHERE service_account_id = ?",
                Integer.class, serviceAccountId);
    }

    private String serviceAccount(String workspace, String name, String roleId, String purpose, String status,
            String requestedBy, String createdAt) {
        String id = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO service_account (id, workspace_id, name, role_id, purpose, status, requested_by,"
                + " created_at) SELECT ?, id, ?, ?, ?, ?, ?, ? FROM workspace WHERE name = ?",
                id, name, roleId, purpose, status, requestedBy, createdAt, workspace);
        return id;
    }

    private void apiKey(String serviceAccountId, String prefix, String createdAt, String lastUsedAt) {
        jdbc.update("INSERT INTO service_account_api_key (id, service_account_id, prefix, secret_hash, created_at,"
                + " last_used_at) VALUES (?, ?, ?, SHA2(?, 256), ?, ?)",
                UUID.randomUUID().toString(), serviceAccountId, prefix, prefix + "-secret", createdAt, lastUsedAt);
    }

    ResultActions listKeys(String sessionToken, String workspace, String id) throws Exception {
        return mockMvc.perform(get("/enterprise-api/workspaces/{name}/service-accounts/{id}/keys", workspace, id)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions list(String sessionToken, String workspace) throws Exception {
        return mockMvc.perform(get("/enterprise-api/workspaces/{name}/service-accounts", workspace)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions revokeKey(String sessionToken, String workspace, String id, String keyId) throws Exception {
        return mockMvc.perform(delete("/enterprise-api/workspaces/{name}/service-accounts/{id}/keys/{keyId}",
                workspace, id, keyId).cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions create(String sessionToken, String workspace, String json) throws Exception {
        return mockMvc.perform(post("/enterprise-api/workspaces/{name}/service-accounts", workspace)
                .cookie(new Cookie("sessionToken", sessionToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    ResultActions issueKey(String sessionToken, String workspace, String id) throws Exception {
        return mockMvc.perform(post("/enterprise-api/workspaces/{name}/service-accounts/{id}/keys", workspace, id)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }
}
