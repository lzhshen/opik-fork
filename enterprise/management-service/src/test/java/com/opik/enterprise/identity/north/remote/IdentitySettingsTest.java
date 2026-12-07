package com.opik.enterprise.identity.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.pl.VerifiedEmployee;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-SET-01 through {@code GET /enterprise-api/settings/identity}: the settings page's identity-source section, read
 * from the deployment configuration (oidc, built-in admin on). Platform admins only; there is no way to change it.
 */
@SpringBootTest(properties = {
        "enterprise.identity.provider=oidc",
        "enterprise.identity.oidc.authorization-uri=https://idp.example.test/authorize",
        "enterprise.identity.oidc.token-uri=https://idp.example.test/token",
        "enterprise.identity.oidc.userinfo-uri=https://idp.example.test/userinfo",
        "enterprise.identity.oidc.client-id=opik",
        "enterprise.identity.oidc.client-secret=opik-secret",
        "enterprise.identity.oidc.redirect-uri=http://localhost:5173/enterprise-api/auth/callback",
        "enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.built-in-admin.enabled=true",
        "enterprise.identity.built-in-admin.password=Adm1n-Pa55word"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class IdentitySettingsTest {

    static final String SETTINGS = "/enterprise-api/settings/identity";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    String zhangWei;
    String liNa;

    @BeforeEach
    void signIn() {
        // One Spring context shares the schema: start from nobody signed in.
        jdbc.update("DELETE FROM identity_session");
        jdbc.update("DELETE FROM identity_user");
        zhangWei = identity.signIn(new VerifiedEmployee("zhang.wei", "张伟", "AI 平台部")).token();
        liNa = identity.signIn(new VerifiedEmployee("li.na", "李娜", "研发 · Agent 组")).token();
    }

    @Test
    void ac1APlatformAdminSeesTheActiveAdapterTheAvailableOnesAndTheBuiltInAdminSwitch() throws Exception {
        mockMvc.perform(as(zhangWei, get(SETTINGS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeAdapter").value("oidc"))
                .andExpect(jsonPath("$.availableAdapters.length()").value(3))
                .andExpect(jsonPath("$.availableAdapters[0].name").value("oidc"))
                .andExpect(jsonPath("$.availableAdapters[0].implemented").value(true))
                .andExpect(jsonPath("$.availableAdapters[1].name").value("local"))
                .andExpect(jsonPath("$.availableAdapters[1].implemented").value(true))
                .andExpect(jsonPath("$.availableAdapters[2].name").value("uass"))
                .andExpect(jsonPath("$.availableAdapters[2].implemented").value(false))
                .andExpect(jsonPath("$.builtInAdminEnabled").value(true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PUT", "POST", "PATCH", "DELETE"})
    void ac2ThereIsNoWayToChangeTheIdentitySourceAndNothingChanges(String method) throws Exception {
        int usersBefore = count("identity_user");
        int sessionsBefore = count("identity_session");

        int status = mockMvc.perform(as(zhangWei, request(HttpMethod.valueOf(method), SETTINGS)
                        .contentType("application/json")
                        .content("{\"activeAdapter\":\"uass\",\"builtInAdminEnabled\":false}")))
                .andReturn().getResponse().getStatus();

        assertThat(status).isIn(404, 405);
        mockMvc.perform(as(zhangWei, get(SETTINGS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeAdapter").value("oidc"))
                .andExpect(jsonPath("$.builtInAdminEnabled").value(true));
        assertThat(count("identity_user")).isEqualTo(usersBefore);
        assertThat(count("identity_session")).isEqualTo(sessionsBefore);
    }

    @Test
    void ac5WithoutALiveSessionTheSettingsAreRefusedWith401AndNothingChanges() throws Exception {
        int usersBefore = count("identity_user");
        int sessionsBefore = count("identity_session");

        mockMvc.perform(get(SETTINGS)).andExpect(status().isUnauthorized());
        mockMvc.perform(as("not-a-session", get(SETTINGS))).andExpect(status().isUnauthorized());

        assertThat(count("identity_user")).isEqualTo(usersBefore);
        assertThat(count("identity_session")).isEqualTo(sessionsBefore);
    }

    @Test
    void ac5AnOrdinaryMemberAskingForTheSettingsDirectlyIsRefusedWith403AndNothingChanges() throws Exception {
        int usersBefore = count("identity_user");
        int sessionsBefore = count("identity_session");

        mockMvc.perform(as(liNa, get(SETTINGS)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PLATFORM_ADMIN_ONLY"))
                .andExpect(jsonPath("$.activeAdapter").doesNotExist());

        assertThat(count("identity_user")).isEqualTo(usersBefore);
        assertThat(count("identity_session")).isEqualTo(sessionsBefore);
    }

    private static MockHttpServletRequestBuilder as(String sessionToken, MockHttpServletRequestBuilder request) {
        return request.cookie(new Cookie(BrowserSignIn.SESSION_COOKIE, sessionToken));
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }
}
