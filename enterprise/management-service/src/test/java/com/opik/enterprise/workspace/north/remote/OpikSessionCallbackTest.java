package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RISK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
 * EN-03 through Opik's session callback ({@code POST /opik/auth-session}, CAP-OPIK-AUTH): the callback is answered by
 * the one access decision against the real MySQL, so pages and Opik's APIs always agree on who may do what.
 */
@SpringBootTest(properties = "enterprise.identity.initial-platform-admins=zhang.wei")
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class OpikSessionCallbackTest {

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

    @ParameterizedTest(name = "AC-1: {0} in {1} asking for {2} -> {3}")
    @CsvSource({
            "wang.lei,  rd-agent-platform, project_create,             200",
            "liu.yang,  rd-agent-platform, project_create,             403",
            "liu.yang,  rd-agent-platform, prompt_view,                200",
            "liu.yang,  rd-agent-platform, trace_span_thread_annotate, 403",
            "chen.jing, cs-chatbot,        trace_span_thread_annotate, 200",
            "chen.jing, cs-chatbot,        prompt_view,                403",
            "li.na,     rd-agent-platform, ai_provider_update,         200",
            "wang.lei,  rd-agent-platform, ai_provider_update,         403"})
    void signedInMemberIsAllowedOrRefusedByRole(String account, String workspace, String permission, int expected)
            throws Exception {
        callback(fixtures.signIn(account), workspace, "/v1/private/projects", List.of(permission))
                .andExpect(status().is(expected));
    }

    @Test
    void endpointDeclaringTwoNamesNeedsBoth() throws Exception {
        List<String> addTraceToDataset = List.of("project_data_view", "dataset_edit");

        callback(fixtures.signIn("chen.jing"), CS, "/v1/private/datasets/0190a1b2-0000-7000-8000-000000000001/items/from-traces", addTraceToDataset)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.user").doesNotExist());
        allowedAs(callback(fixtures.signIn("li.na"), CS, "/v1/private/datasets/0190a1b2-0000-7000-8000-000000000001/items/from-traces",
                addTraceToDataset), "li.na", CS);
    }

    @Test
    void workspaceThePersonIsNotAMemberOfIsRefusedWith403() throws Exception {
        String liuYang = fixtures.signIn("liu.yang");

        callback(liuYang, CS, "/v1/private/projects", List.of("project_data_view"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.workspaceId").doesNotExist());
        allowedAs(callback(liuYang, RD, "/v1/private/projects", List.of("project_data_view")), "liu.yang", RD);
    }

    @Test
    void usAuth02Ac6OpeningAWorkspaceOnlyByItsAddressIsRefusedWithoutSideEffects() throws Exception {
        String liuYang = fixtures.signIn("liu.yang");
        int membersBefore = jdbc.queryForObject("SELECT COUNT(*) FROM workspace_member", Integer.class);
        String workspacesBefore = jdbc.queryForObject(
                "SELECT GROUP_CONCAT(name, status ORDER BY name) FROM workspace", String.class);

        for (String path : List.of("/v1/private/projects", "/v1/private/traces", "/v1/private/datasets")) {
            callback(liuYang, CS, path, null)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.workspaceName").doesNotExist());
        }
        allowedAs(callback(liuYang, RD, "/v1/private/projects", List.of("project_data_view")), "liu.yang", RD);

        assertThat(
                jdbc.queryForObject("SELECT COUNT(*) FROM workspace_member", Integer.class)).isEqualTo(membersBefore);
        assertThat(jdbc.queryForObject(
                "SELECT GROUP_CONCAT(name, status ORDER BY name) FROM workspace", String.class))
                .isEqualTo(workspacesBefore);
    }

    @Test
    void samePersonIsJudgedByTheRoleOfEachWorkspace() throws Exception {
        String liNa = fixtures.signIn("li.na");

        callback(liNa, CS, "/v1/private/llm-provider-key", List.of("ai_provider_update"))
                .andExpect(status().isForbidden());
        allowedAs(callback(liNa, RD, "/v1/private/llm-provider-key", List.of("ai_provider_update")), "li.na", RD);
    }

    @Test
    void platformAdminCountsAsManageInAnyUnarchivedWorkspace() throws Exception {
        allowedAs(callback(fixtures.signIn("zhang.wei"), RISK, "/v1/private/workspaces/configurations",
                List.of("workspace_settings_configure")), "zhang.wei", RISK);
        callback(fixtures.signIn("zhao.min"), RISK, "/v1/private/workspaces/configurations",
                List.of("workspace_settings_configure"))
                .andExpect(status().isForbidden());
    }

    @Test
    void allowedAnswerTellsOpikWhoIsActingAndInWhichWorkspace() throws Exception {
        String wangLei = fixtures.signIn("wang.lei");

        allowedAs(callback(wangLei, RD, "/v1/private/projects", List.of("project_create")), "wang.lei", RD)
                .andExpect(jsonPath("$.workspaceId").value(not(fixtures.workspaceId(CS))))
                .andExpect(jsonPath("$.sessionToken").doesNotExist())
                .andExpect(content().string(not(containsString(wangLei))));

        String liNa = fixtures.signIn("li.na");
        allowedAs(callback(liNa, CS, "/v1/private/projects", List.of("project_create")), "li.na", CS);
        allowedAs(callback(liNa, RD, "/v1/private/projects", List.of("project_create")), "li.na", RD);
    }

    @ParameterizedTest(name = "AC-9: unknown permission name refused to {0}")
    @CsvSource({"li.na", "zhang.wei"})
    void permissionNameOutsideTheCatalogIsRefusedEvenToManageAndPlatformAdmin(String account) throws Exception {
        String session = fixtures.signIn(account);

        callback(session, RD, "/v1/private/projects", List.of("made_up_permission"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.user").doesNotExist());
        callback(session, RD, "/v1/private/projects", List.of("project_data_view", "made_up_permission"))
                .andExpect(status().isForbidden());
        allowedAs(callback(session, RD, "/v1/private/projects", List.of("project_data_view")), account, RD);
    }

    @ParameterizedTest(name = "AC-10: address outside the address table refused to {0}")
    @CsvSource({"li.na", "zhang.wei"})
    void addressOutsideTheAddressTableIsRefusedEvenToManageAndPlatformAdmin(String account) throws Exception {
        String session = fixtures.signIn(account);

        callback(session, RD, "/v1/private/not-an-opik-endpoint", null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.user").doesNotExist());
        callback(session, RD, "/v1/private/not-an-opik-endpoint", List.of())
                .andExpect(status().isForbidden());
    }

    @Test
    void writeAddressWithoutNamesIsJudgedByTheAddressTable() throws Exception {
        callback(fixtures.signIn("liu.yang"), RD, "/v1/private/otel/v1/traces", null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.workspaceId").doesNotExist());
        allowedAs(callback(fixtures.signIn("wang.lei"), RD, "/v1/private/otel/v1/traces", null), "wang.lei", RD);
    }

    @Test
    void readAddressWithoutNamesIsAllowedToAnyMember() throws Exception {
        allowedAs(callback(fixtures.signIn("chen.jing"), CS, "/v1/private/traces", null), "chen.jing", CS);
        callback(fixtures.signIn("liu.yang"), CS, "/v1/private/traces", null)
                .andExpect(status().isForbidden());
    }

    @Test
    void requestWithoutAValidSessionIsUnauthenticated() throws Exception {
        expectUnauthenticated(callback(null, RD, "/v1/private/projects", List.of("project_data_view")));
        expectUnauthenticated(callback(null, RD, "/v1/private/traces", null));
        expectUnauthenticated(callback("not-a-session", RD, "/v1/private/projects", List.of("project_data_view")));
        expectUnauthenticated(callback(null, RD, "/v1/private/projects", List.of("made_up_permission")));
    }

    @Test
    void expiredSessionOrDeactivatedAccountIsUnauthenticated() throws Exception {
        String expired = fixtures.signIn("liu.yang");
        jdbc.update("UPDATE identity_session SET expires_at = NOW(3) - INTERVAL 1 MINUTE WHERE account = 'liu.yang'");
        expectUnauthenticated(callback(expired, RD, "/v1/private/projects", List.of("project_data_view")));

        String deactivated = fixtures.signIn("sun.hao");
        jdbc.update("UPDATE identity_user SET status = 'DEACTIVATED' WHERE account = 'sun.hao'");
        try {
            expectUnauthenticated(callback(deactivated, "risk-llm-eval", "/v1/private/projects",
                    List.of("project_data_view")));
        } finally {
            jdbc.update("UPDATE identity_user SET status = 'ACTIVE' WHERE account = 'sun.hao'");
        }
    }

    @Test
    void workspaceIdLookupStaysRefusedSoOpikNeverFallsBackToPublicReads() throws Exception {
        mockMvc.perform(get("/workspaces/workspace-id").param("name", RD))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.workspaceId").doesNotExist());
    }

    private void expectUnauthenticated(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.user").doesNotExist())
                .andExpect(jsonPath("$.workspaceId").doesNotExist());
    }

    ResultActions callback(String sessionToken, String workspaceName, String path, List<String> permissions)
            throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("workspaceName", workspaceName);
        body.put("path", path);
        if (permissions != null) {
            body.put("requiredPermissions", permissions);
        }
        var request = post("/opik/auth-session")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body));
        if (sessionToken != null) {
            request.cookie(new Cookie("sessionToken", sessionToken));
        }
        return mockMvc.perform(request);
    }

    ResultActions allowedAs(ResultActions result, String account, String workspaceName) throws Exception {
        return result.andExpect(status().isOk())
                .andExpect(jsonPath("$.user").value(account))
                .andExpect(jsonPath("$.workspaceId").value(fixtures.workspaceId(workspaceName)))
                .andExpect(jsonPath("$.workspaceName").value(workspaceName));
    }

}
