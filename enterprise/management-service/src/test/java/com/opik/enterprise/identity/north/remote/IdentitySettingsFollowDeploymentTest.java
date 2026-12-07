package com.opik.enterprise.identity.north.remote;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.pl.VerifiedEmployee;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * US-SET-01 AC-1: the identity settings follow the deployment instead of a fixed answer. Here the stub adapter is
 * selected and the built-in admin account is off.
 */
@SpringBootTest(properties = {
        "enterprise.identity.provider=stub",
        "enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.built-in-admin.enabled=false"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class IdentitySettingsFollowDeploymentTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    String zhangWei;

    @BeforeEach
    void signIn() {
        jdbc.update("DELETE FROM identity_session");
        jdbc.update("DELETE FROM identity_user");
        zhangWei = identity.signIn(new VerifiedEmployee("zhang.wei", "张伟", "AI 平台部")).token();
    }

    @Test
    void ac1TheActiveAdapterAndTheBuiltInAdminSwitchComeFromTheDeployment() throws Exception {
        mockMvc.perform(get(IdentitySettingsTest.SETTINGS)
                        .cookie(new Cookie(BrowserSignIn.SESSION_COOKIE, zhangWei)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeAdapter").value("stub"))
                .andExpect(jsonPath("$.availableAdapters[2].name").value("uass"))
                .andExpect(jsonPath("$.builtInAdminEnabled").value(false));
    }
}
