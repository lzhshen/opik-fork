package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * US-USR-03 across the access decision: once deactivated, a person's session gets nowhere, neither through Opik's
 * session callback nor the management service; reactivated, they are back in the workspaces they were in with the
 * same role; a service account they applied for keeps working all along. Real MySQL, fixtures.md data.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class DeactivatedUserAccessTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    AccessFixtures fixtures;
    String zhangWei;

    @BeforeEach
    void seed() {
        // One Spring context shares the schema: start every case from fixtures.md as written.
        jdbc.update("DELETE FROM service_account_api_key");
        jdbc.update("DELETE FROM service_account");
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        jdbc.update("UPDATE identity_user SET status = 'ACTIVE'");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
        zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM service_account_api_key");
        jdbc.update("DELETE FROM service_account");
        jdbc.update("UPDATE identity_user SET status = 'ACTIVE'");
    }

    @Test
    void ac3LiuYangsNextRequestInRdAgentPlatformIsRefusedOnceDeactivated() throws Exception {
        String liuYang = fixtures.signIn("liu.yang", "刘洋", "产品部");
        sessionCallback(liuYang, "project_data_view").andExpect(status().isOk())
                .andExpect(jsonPath("$.user").value("liu.yang"));

        changeStatus("liu.yang", "deactivate");

        sessionCallback(liuYang, "project_data_view").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.user").doesNotExist());
        enterpriseApi(liuYang, "/enterprise-api/workspaces/mine").andExpect(status().isUnauthorized());
        enterpriseApi(liuYang, "/enterprise-api/workspaces/" + RD + "/my-permissions")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ac2ADeactivatedPersonCannotGetAnyWorkspaceBySigningInAgain() throws Exception {
        fixtures.signIn("liu.yang", "刘洋", "产品部");
        changeStatus("liu.yang", "deactivate");

        assertThatThrownBy(() -> fixtures.signIn("liu.yang", "刘洋", "产品部"))
                .isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM identity_session"
                + " WHERE account = 'liu.yang' AND ended_by_deactivation = FALSE", Integer.class)).isZero();
    }

    @Test
    void ac4ReactivatedLiuYangIsBackInRdAgentPlatformStillAsRead() throws Exception {
        fixtures.signIn("liu.yang", "刘洋", "产品部");
        changeStatus("liu.yang", "deactivate");

        changeStatus("liu.yang", "reactivate");
        String liuYang = fixtures.signIn("liu.yang", "刘洋", "产品部");

        enterpriseApi(liuYang, "/enterprise-api/workspaces/mine").andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name=='" + RD + "')].role").value("Read"));
        enterpriseApi(liuYang, "/enterprise-api/workspaces/" + RD + "/my-permissions").andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("Read"));
        sessionCallback(liuYang, "prompt_view").andExpect(status().isOk())
                .andExpect(jsonPath("$.user").value("liu.yang"));
        sessionCallback(liuYang, "prompt_create").andExpect(status().isForbidden());
    }

    @Test
    void ac6TheKeyOfTheServiceAccountLiNaAppliedForStillReadsPromptsAfterSheIsDeactivated() throws Exception {
        String liNa = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
        JsonNode supportAgent = body(mockMvc.perform(post("/enterprise-api/workspaces/{name}/service-accounts", RD)
                .cookie(new Cookie("sessionToken", liNa))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(Map.of("name", "support-agent-prod", "role", "Read",
                        "purpose", "客服 Agent 线上服务运行时读取提示词"))))
                .andExpect(status().is2xxSuccessful()));
        String id = supportAgent.get("id").asText();
        mockMvc.perform(post("/enterprise-api/service-accounts/{id}/approve", id)
                .cookie(new Cookie("sessionToken", zhangWei))).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.requestedByName").value("李娜"));
        String key = body(mockMvc.perform(post("/enterprise-api/workspaces/{name}/service-accounts/{id}/keys", RD, id)
                .cookie(new Cookie("sessionToken", liNa)))
                .andExpect(status().isCreated())).get("secret").asText();
        keyCallback(key, "prompt_view").andExpect(status().isOk());

        changeStatus("li.na", "deactivate");

        sessionCallback(liNa, "prompt_view").andExpect(status().isUnauthorized());
        keyCallback(key, "prompt_view").andExpect(status().isOk())
                .andExpect(jsonPath("$.user").value("support-agent-prod"))
                .andExpect(jsonPath("$.workspaceName").value(RD));
    }

    private void changeStatus(String account, String action) throws Exception {
        mockMvc.perform(post("/enterprise-api/users/{account}/" + action, account)
                .cookie(new Cookie("sessionToken", zhangWei)))
                .andExpect(status().isOk());
    }

    private ResultActions enterpriseApi(String sessionToken, String path) throws Exception {
        return mockMvc.perform(get(path).cookie(new Cookie("sessionToken", sessionToken)));
    }

    private ResultActions sessionCallback(String sessionToken, String permission) throws Exception {
        return mockMvc.perform(post("/opik/auth-session")
                .cookie(new Cookie("sessionToken", sessionToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(callbackBody(permission))));
    }

    private ResultActions keyCallback(String key, String permission) throws Exception {
        return mockMvc.perform(post("/opik/auth")
                .header(HttpHeaders.AUTHORIZATION, key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(callbackBody(permission))));
    }

    private static Map<String, Object> callbackBody(String permission) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("workspaceName", RD);
        body.put("path", "/v1/private/prompts");
        body.put("requiredPermissions", List.of(permission));
        return body;
    }

    private static JsonNode body(ResultActions result) throws Exception {
        return JSON.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
