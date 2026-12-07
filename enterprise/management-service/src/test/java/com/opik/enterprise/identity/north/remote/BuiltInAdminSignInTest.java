package com.opik.enterprise.identity.north.remote;

import static com.opik.enterprise.identity.north.remote.BrowserSignIn.SESSION_COOKIE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** EN-02 AC-3: with the built-in admin account enabled, admin signs in and is a platform admin. */
@SpringBootTest(properties = {
        "enterprise.identity.built-in-admin.enabled=true",
        "enterprise.identity.built-in-admin.password=" + BuiltInAdminSignInTest.PASSWORD})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class BuiltInAdminSignInTest {

    static final String PASSWORD = "Adm1n-Pa55word";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void theLoginPageIsToldTheBuiltInAdminIsEnabled() throws Exception {
        mockMvc.perform(get("/enterprise-api/auth/sign-in-options"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.builtInAdminEnabled").value(true));
    }

    @Test
    void adminSignsInWithTheConfiguredPasswordAndIsPlatformAdmin() throws Exception {
        Cookie session = mockMvc.perform(localLogin("admin", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(cookie().httpOnly(SESSION_COOKIE, true))
                .andExpect(jsonPath("$.account").value("admin"))
                .andExpect(jsonPath("$.platformRole").value("PLATFORM_ADMIN"))
                .andReturn().getResponse().getCookie(SESSION_COOKIE);

        String body = mockMvc.perform(get("/enterprise-api/auth/me").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account").value("admin"))
                .andExpect(jsonPath("$.platformRole").value("PLATFORM_ADMIN"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain(PASSWORD);
    }

    static Stream<Arguments> wrongCredentials() {
        return Stream.of(
                Arguments.of("admin", "wrong-password"),
                Arguments.of("root", PASSWORD),
                Arguments.of("zhang.wei", PASSWORD),
                Arguments.of("admin", ""));
    }

    @ParameterizedTest(name = "{0} / wrong credential is refused with 401 and opens no session")
    @MethodSource("wrongCredentials")
    void wrongCredentialsAreRefusedWithoutASession(String username, String password) throws Exception {
        int sessionsBefore = sessions();

        String body = mockMvc.perform(localLogin(username, password))
                .andExpect(status().isUnauthorized())
                .andExpect(cookie().doesNotExist(SESSION_COOKIE))
                .andReturn().getResponse().getContentAsString();

        assertThat(sessions()).isEqualTo(sessionsBefore);
        assertThat(body).doesNotContain(PASSWORD);
    }

    static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder localLogin(
            String username, String password) {
        return post("/enterprise-api/auth/local-login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
    }

    private int sessions() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM identity_session", Integer.class);
    }
}
