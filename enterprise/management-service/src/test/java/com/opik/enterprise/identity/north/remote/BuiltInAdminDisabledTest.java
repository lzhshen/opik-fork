package com.opik.enterprise.identity.north.remote;

import static com.opik.enterprise.identity.north.remote.BrowserSignIn.SESSION_COOKIE;
import static com.opik.enterprise.identity.north.remote.BuiltInAdminSignInTest.localLogin;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * EN-02 AC-4: with the built-in admin account switched off the login page is told so, and calling the local login
 * endpoint directly is refused even with what would be the right password — no cookie, no user, no session.
 */
@SpringBootTest(properties = {
        "enterprise.identity.built-in-admin.enabled=false",
        "enterprise.identity.built-in-admin.password=" + BuiltInAdminDisabledTest.LEFTOVER_PASSWORD})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class BuiltInAdminDisabledTest {

    static final String LEFTOVER_PASSWORD = "Adm1n-Pa55word";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void theLoginPageIsToldTheBuiltInAdminIsOff() throws Exception {
        mockMvc.perform(get("/enterprise-api/auth/sign-in-options"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.builtInAdminEnabled").value(false));
    }

    @Test
    void localLoginIsRefusedWithoutAnySideEffect() throws Exception {
        mockMvc.perform(localLogin("admin", LEFTOVER_PASSWORD))
                .andExpect(status().isForbidden())
                .andExpect(cookie().doesNotExist(SESSION_COOKIE));

        assertThat(count("SELECT COUNT(*) FROM identity_user WHERE account = 'admin'")).isZero();
        assertThat(count("SELECT COUNT(*) FROM identity_session")).isZero();
    }

    private int count(String sql) {
        return jdbcTemplate.queryForObject(sql, Integer.class);
    }
}
