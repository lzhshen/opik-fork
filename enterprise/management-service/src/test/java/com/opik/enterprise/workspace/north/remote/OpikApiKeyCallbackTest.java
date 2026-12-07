package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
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
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * US-SA-04 through Opik's API-key callback ({@code POST /opik/auth}, {@code authorizeApiKey}): the key Opik forwards
 * in the {@code Authorization} header is only good in its own workspace and by its Read or Write role. The service
 * accounts and keys are made through the real management endpoints; real MySQL, fixtures.md data.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class OpikApiKeyCallbackTest {

    static final String OTLP_TRACES = "/v1/private/otel/v1/traces";

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    AccessFixtures fixtures;

    String liNa;
    String ciRegressionId;
    String ciRegressionKey;
    String ciRegressionOtherKey;
    String supportAgentId;
    String supportAgentKey;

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
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        JsonNode ci = createInEffect(zhangWei, RD, "ci-regression-eval", "Write",
                "CI 流水线跑回归评测，写入实验结果");
        ciRegressionId = ci.get("id").asText();
        ciRegressionKey = ci.get("initialKey").get("secret").asText();
        ciRegressionOtherKey = issueKey(liNa, RD, ciRegressionId).get("secret").asText();
        JsonNode support = createInEffect(zhangWei, RD, "support-agent-prod", "Read",
                "客服 Agent 线上服务运行时读取提示词");
        supportAgentId = support.get("id").asText();
        supportAgentKey = support.get("initialKey").get("secret").asText();
    }

    @AfterEach
    void cleanServiceAccounts() {
        // Other workspace tests share this schema and delete from workspace without knowing about service_account.
        jdbc.update("DELETE FROM service_account_api_key");
        jdbc.update("DELETE FROM service_account");
    }

    @ParameterizedTest(name = "AC-1: the key of {0} in {1}: {2} -> {4}")
    @CsvSource({
            "ci-regression-eval, rd-agent-platform, create an experiment,       experiment_create,  200",
            "ci-regression-eval, rd-agent-platform, report traces over OTLP,    '',                 200",
            "support-agent-prod, rd-agent-platform, read prompts,               prompt_view,        200",
            "support-agent-prod, rd-agent-platform, report traces over OTLP,    '',                 403",
            "support-agent-prod, rd-agent-platform, create a prompt,            prompt_create,      403",
            "ci-regression-eval, cs-chatbot,        read the project list,      project_data_view,  403",
            "ci-regression-eval, rd-agent-platform, change an AI provider,      ai_provider_update, 403"})
    void ac1AKeyIsAllowedOnlyInItsWorkspaceAndByItsRole(String serviceAccount, String workspace, String operation,
            String permission, int expected) throws Exception {
        String key = serviceAccount.equals("ci-regression-eval") ? ciRegressionKey : supportAgentKey;
        ResultActions result = permission.isEmpty()
                ? callback(key, workspace, OTLP_TRACES)
                : callback(key, workspace, "/v1/private/any", permission);

        if (expected == 200) {
            allowedAs(result, serviceAccount, workspace);
        } else {
            refused(result, expected);
        }
    }

    @ParameterizedTest(name = "AC-1: an unrecognised request ({0}) is refused even to a Write key")
    @CsvSource({"a permission name outside the catalog, not_a_permission", "an address outside the address table, ''"})
    void ac1AnUnrecognisedRequestIsRefused(String situation, String permission) throws Exception {
        ResultActions result = permission.isEmpty()
                ? callback(ciRegressionKey, RD, "/v1/private/not-an-opik-address")
                : callback(ciRegressionKey, RD, "/v1/private/any", permission);

        refused(result, 403);
    }

    @Test
    void ac2AReadOnlyKeyThatJustReadIsStillRefusedTheWriteRightAfter() throws Exception {
        allowedAs(callback(supportAgentKey, RD, "/v1/private/projects", "project_data_view"), "support-agent-prod", RD);

        refused(callback(supportAgentKey, RD, OTLP_TRACES), 403);
    }

    @Test
    void ac3ADeletedKeyIsRefusedAtOnceWhileTheAccountsOtherKeyStillWorks() throws Exception {
        allowedAs(callback(ciRegressionKey, RD, "/v1/private/any", "experiment_create"), "ci-regression-eval", RD);
        String keyId = jdbc.queryForObject("SELECT id FROM service_account_api_key WHERE secret_hash = SHA2(?, 256)",
                String.class, ciRegressionKey);

        mockMvc.perform(delete("/enterprise-api/workspaces/{name}/service-accounts/{id}/keys/{keyId}", RD,
                ciRegressionId, keyId).cookie(new Cookie("sessionToken", liNa)))
                .andExpect(status().is2xxSuccessful());

        refused(callback(ciRegressionKey, RD, "/v1/private/any", "experiment_create"), 401);
        allowedAs(callback(ciRegressionOtherKey, RD, "/v1/private/any", "experiment_create"), "ci-regression-eval",
                RD);
    }

    @ParameterizedTest(name = "AC-4: {0} is answered 401")
    @CsvSource(value = {"a made-up key, opik_sa_0123456789abcdef0123456789abcdef", "a blank key, '   '",
            "no key at all, NULL"}, nullValues = "NULL")
    void ac4AKeyThatIsNotOneIsUnauthenticated(String situation, String key) throws Exception {
        refused(callback(key, RD, "/v1/private/projects", "project_data_view"), 401);
    }

    @Test
    void ac6WhatTheKeyWritesIsRecordedUnderTheServiceAccountsName() throws Exception {
        allowedAs(callback(ciRegressionKey, RD, "/v1/private/experiments", "experiment_create"), "ci-regression-eval",
                RD);
    }

    @Test
    void ac7AnAllowedCallShowsAsTheServiceAccountsLastUseInTheList() throws Exception {
        assertThat(lastUsedAt("support-agent-prod")).as("never used yet").isNull();
        Instant before = Instant.now().truncatedTo(ChronoUnit.SECONDS);

        allowedAs(callback(supportAgentKey, RD, "/v1/private/prompts", "prompt_view"), "support-agent-prod", RD);

        assertThat(lastUsedAt("support-agent-prod")).isNotNull()
                .isBetween(before, Instant.now().plusSeconds(1));
        assertThat(lastUsedAt("ci-regression-eval")).as("another account's keys are untouched").isNull();
    }

    @Test
    void ac7TheLastUseIsRewrittenAtMostOnceAMinute() throws Exception {
        callback(supportAgentKey, RD, "/v1/private/prompts", "prompt_view").andExpect(status().isOk());
        Instant first = lastUsedAt("support-agent-prod");

        callback(supportAgentKey, RD, "/v1/private/prompts", "prompt_view").andExpect(status().isOk());
        assertThat(lastUsedAt("support-agent-prod")).as("again within the minute").isEqualTo(first);

        jdbc.update("UPDATE service_account_api_key SET last_used_at = last_used_at - INTERVAL 2 MINUTE"
                + " WHERE service_account_id = ?", supportAgentId);
        Instant twoMinutesAgo = lastUsedAt("support-agent-prod");
        callback(supportAgentKey, RD, "/v1/private/prompts", "prompt_view").andExpect(status().isOk());
        assertThat(lastUsedAt("support-agent-prod")).as("more than a minute later").isAfter(twoMinutesAgo);
    }

    @Test
    void ac5RefusedCallsChangeNothingNotEvenTheLastUse() throws Exception {
        List<Map<String, Object>> before = keysTable();

        refused(callback(supportAgentKey, RD, OTLP_TRACES), 403);
        refused(callback(supportAgentKey, RD, "/v1/private/prompts", "prompt_create"), 403);
        refused(callback(ciRegressionKey, CS, "/v1/private/projects", "project_data_view"), 403);
        refused(callback("opik_sa_0123456789abcdef0123456789abcdef", RD, OTLP_TRACES), 401);

        assertThat(keysTable()).isEqualTo(before);
        assertThat(lastUsedAt("support-agent-prod")).isNull();
        assertThat(lastUsedAt("ci-regression-eval")).isNull();
    }

    /** The "last used" column li.na sees in the workspace's service account list. */
    private Instant lastUsedAt(String serviceAccount) throws Exception {
        JsonNode listed = body(mockMvc.perform(get("/enterprise-api/workspaces/{name}/service-accounts", RD)
                .cookie(new Cookie("sessionToken", liNa))).andExpect(status().isOk()));
        for (JsonNode row : listed) {
            if (row.get("name").asText().equals(serviceAccount)) {
                JsonNode lastUsed = row.get("lastUsedAt");
                return lastUsed == null || lastUsed.isNull() ? null : Instant.parse(lastUsed.asText());
            }
        }
        throw new AssertionError(serviceAccount + " is not listed");
    }

    private List<Map<String, Object>> keysTable() {
        return jdbc.queryForList("SELECT a.id, a.status, k.id AS key_id, k.secret_hash, k.last_used_at"
                + " FROM service_account a LEFT JOIN service_account_api_key k ON k.service_account_id = a.id"
                + " ORDER BY a.id, k.id");
    }

    void allowedAs(ResultActions result, String account, String workspaceName) throws Exception {
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.user").value(account))
                .andExpect(jsonPath("$.workspaceId").value(fixtures.workspaceId(workspaceName)))
                .andExpect(jsonPath("$.workspaceName").value(workspaceName));
    }

    void refused(ResultActions result, int code) throws Exception {
        result.andExpect(status().is(code))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.msg").isNotEmpty())
                .andExpect(jsonPath("$.user").doesNotExist())
                .andExpect(jsonPath("$.workspaceId").doesNotExist());
    }

    /** Opik's {@code RemoteAuthService} callback: the key as is in {@code Authorization}, no names for addresses. */
    ResultActions callback(String key, String workspaceName, String path, String... permissions) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("workspaceName", workspaceName);
        body.put("path", path);
        if (permissions.length > 0) {
            body.put("requiredPermissions", List.of(permissions));
        }
        var request = post("/opik/auth").contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body));
        if (key != null) {
            request.header(HttpHeaders.AUTHORIZATION, key);
        }
        return mockMvc.perform(request);
    }

    private JsonNode createInEffect(String platformAdmin, String workspace, String name, String role, String purpose)
            throws Exception {
        String json = JSON.writeValueAsString(Map.of("name", name, "role", role, "purpose", purpose));
        return body(mockMvc.perform(post("/enterprise-api/workspaces/{name}/service-accounts", workspace)
                .cookie(new Cookie("sessionToken", platformAdmin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated()));
    }

    JsonNode issueKey(String sessionToken, String workspace, String id) throws Exception {
        return body(mockMvc.perform(post("/enterprise-api/workspaces/{name}/service-accounts/{id}/keys", workspace, id)
                .cookie(new Cookie("sessionToken", sessionToken)))
                .andExpect(status().isCreated()));
    }

    private static JsonNode body(ResultActions result) throws Exception {
        return JSON.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
