package com.opik.enterprise.workspace.north.remote;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import jakarta.servlet.http.Cookie;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * CAP-OPIK-AUTH contract in the EN-01 skeleton: until login (EN-02) and access decisions (EN-03) exist, every
 * callback Opik makes is refused, so Opik refuses the original request (AC-2) and never falls back to public reads.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class OpikAuthCallbackTest {

    private static final String PROJECTS_CALLBACK_BODY =
            "{\"workspaceName\":\"any-ws\",\"path\":\"/v1/private/projects\"}";

    @Autowired
    MockMvc mockMvc;

    static Stream<Arguments> authCallbacks() {
        return Stream.of(
                Arguments.of("auth-session without session cookie", post("/opik/auth-session")),
                Arguments.of("auth-session with session cookie",
                        post("/opik/auth-session").cookie(new Cookie("sessionToken", "any-session"))),
                Arguments.of("auth without Authorization header", post("/opik/auth")),
                Arguments.of("auth with Authorization header",
                        post("/opik/auth").header(HttpHeaders.AUTHORIZATION, "any-api-key")));
    }

    @ParameterizedTest(name = "{0} is refused with 401")
    @MethodSource("authCallbacks")
    void refusesEveryAuthCallback(String scenario, MockHttpServletRequestBuilder callback) throws Exception {
        mockMvc.perform(callback.contentType(MediaType.APPLICATION_JSON).content(PROJECTS_CALLBACK_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.msg").isNotEmpty())
                .andExpect(jsonPath("$.workspaceId").doesNotExist())
                .andExpect(jsonPath("$.user").doesNotExist());
    }

    @Test
    void refusesWorkspaceIdLookupSoOpikNeverFallsBackToPublicVisibility() throws Exception {
        mockMvc.perform(get("/workspaces/workspace-id").param("name", "any-ws"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.workspaceId").doesNotExist());
    }
}
