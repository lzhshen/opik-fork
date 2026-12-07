package com.opik.enterprise.workspace.north.remote;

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
