package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import jakarta.servlet.http.Cookie;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * US-NAV-02 at Opik's session callback ({@code POST /opik/auth-session}, CAP-OPIK-AUTH): a write sent straight to Opik's
 * API, past the page that hides its button, is refused exactly as the role says, and refusing it changes nothing;
 * the same request from someone whose role allows it goes through. The addresses and permission names are what Opik
 * 2.4.0 declares on those endpoints ({@code @RequiredPermissions}).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class UsNav02AuthCallbackTest {

    private static final String TRACE = "0190a1b2-0000-7000-8000-0000000000aa";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    ObjectMapper json;

    AccessFixtures fixtures;

    @BeforeEach
    void seed() {
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
    }

    @ParameterizedTest(name = "AC-2: {0} in {1} -> {3} {2} refused; {4} in {5} allowed")
    @CsvSource({
            // 刘洋 creating a prompt in rd-agent-platform
            "liu.yang,  rd-agent-platform, /v1/private/prompts,                    prompt_create,              wang.lei, rd-agent-platform",
            // 刘洋 deleting a trace in rd-agent-platform
            "liu.yang,  rd-agent-platform, /v1/private/traces/delete,              trace_delete,               wang.lei, rd-agent-platform",
            // 刘洋 scoring a trace in rd-agent-platform
            "liu.yang,  rd-agent-platform, /v1/private/traces/" + TRACE + "/feedback-scores, trace_span_thread_annotate, chen.jing, cs-chatbot",
            // 陈静 creating a project in cs-chatbot
            "chen.jing, cs-chatbot,        /v1/private/projects,                   project_create,             wang.lei, rd-agent-platform",
            // 王磊 changing rd-agent-platform's AI provider configuration
            "wang.lei,  rd-agent-platform, /v1/private/llm-provider-key,           ai_provider_update,         li.na,    rd-agent-platform"})
    void writeSentStraightToOpikIsRefusedWithoutSideEffectsAndAllowedToARoleThatHasIt(String account, String workspace,
            String path, String permission, String allowedAccount, String allowedWorkspace) throws Exception {
        String session = fixtures.signIn(account);
        String before = snapshot();

        refused(callback(session, workspace, path, permission));
        unauthenticated(callback(null, workspace, path, permission));

        assertThat(snapshot()).isEqualTo(before);
        allowedAs(callback(fixtures.signIn(allowedAccount), allowedWorkspace, path, permission),
                allowedAccount, allowedWorkspace);
    }

    @Test
    void ac3WriteCreatesAProjectInRdAgentPlatform() throws Exception {
        allowedAs(callback(fixtures.signIn("wang.lei"), RD, "/v1/private/projects", "project_create"),
                "wang.lei", RD);
    }

    @Test
    void ac4AnnotateScoresATraceInCsChatbotButCannotCreateADataset() throws Exception {
        String chenJing = fixtures.signIn("chen.jing");
        String before = snapshot();

        allowedAs(callback(chenJing, CS, "/v1/private/traces/" + TRACE + "/feedback-scores",
                "trace_span_thread_annotate"), "chen.jing", CS);
        refused(callback(chenJing, CS, "/v1/private/datasets", "dataset_create"));
        unauthenticated(callback(null, CS, "/v1/private/datasets", "dataset_create"));

        assertThat(snapshot()).isEqualTo(before);
        allowedAs(callback(fixtures.signIn("li.na"), CS, "/v1/private/datasets", "dataset_create"), "li.na", CS);
    }

    @Test
    void ac5OnlyTheManagerChangesRdAgentPlatformsWorkspaceConfiguration() throws Exception {
        String wangLei = fixtures.signIn("wang.lei");
        String liuYang = fixtures.signIn("liu.yang");
        String before = snapshot();

        refused(callback(wangLei, RD, "/v1/private/workspaces/configurations",
                "workspace_settings_configure"));
        refused(callback(liuYang, RD, "/v1/private/workspaces/configurations",
                "workspace_settings_configure"));
        unauthenticated(callback(null, RD, "/v1/private/workspaces/configurations", "workspace_settings_configure"));

        assertThat(snapshot()).isEqualTo(before);
        allowedAs(callback(fixtures.signIn("li.na"), RD, "/v1/private/workspaces/configurations",
                "workspace_settings_configure"), "li.na", RD);
    }

    /** Everything the management service holds about workspaces, members, roles and people. */
    private String snapshot() {
        return String.join("|",
                jdbc.queryForObject("SELECT COALESCE(GROUP_CONCAT(CONCAT_WS(',', name, status) ORDER BY name), '') "
                        + "FROM workspace", String.class),
                jdbc.queryForObject("SELECT COALESCE(GROUP_CONCAT(CONCAT_WS(',', workspace_id, account, role_id) "
                        + "ORDER BY workspace_id, account), '') FROM workspace_member", String.class),
                jdbc.queryForObject("SELECT COUNT(*) FROM workspace_role", String.class),
                jdbc.queryForObject("SELECT COALESCE(GROUP_CONCAT(CONCAT_WS(',', account, status) ORDER BY account), '') "
                        + "FROM identity_user", String.class));
    }

    private void refused(ResultActions result) throws Exception {
        result.andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.user").doesNotExist())
                .andExpect(jsonPath("$.workspaceId").doesNotExist());
    }

    private void unauthenticated(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.user").doesNotExist())
                .andExpect(jsonPath("$.workspaceId").doesNotExist());
    }

    private void allowedAs(ResultActions result, String account, String workspaceName) throws Exception {
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.user").value(account))
                .andExpect(jsonPath("$.workspaceId").value(fixtures.workspaceId(workspaceName)))
                .andExpect(jsonPath("$.workspaceName").value(workspaceName));
    }

    private ResultActions callback(String sessionToken, String workspaceName, String path, String permission)
            throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("workspaceName", workspaceName);
        body.put("path", path);
        body.put("requiredPermissions", List.of(permission));
        var request = post("/opik/auth-session")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body));
        if (sessionToken != null) {
            request.cookie(new Cookie("sessionToken", sessionToken));
        }
        return mockMvc.perform(request);
    }
}
