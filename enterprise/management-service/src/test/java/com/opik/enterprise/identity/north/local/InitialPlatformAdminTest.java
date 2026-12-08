package com.opik.enterprise.identity.north.local;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.pl.SessionPrincipal;
import com.opik.enterprise.identity.pl.VerifiedEmployee;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** AC-12 / Q5: the deployment's initial platform admin list takes effect at that person's first sign-in. */
@SpringBootTest(properties = "enterprise.identity.initial-platform-admins=zhang.wei")
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class InitialPlatformAdminTest {

    private static final String RISK = "risk-llm-eval";

    @Autowired
    IdentityAppService identity;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    MockMvc mockMvc;

    @BeforeEach
    void freshStart() {
        forgetPeopleUnderTest();
        jdbc.update("INSERT IGNORE INTO workspace (id, name, status, created_at) VALUES (?, ?, 'ACTIVE', NOW(3))",
                UUID.randomUUID().toString(), RISK);
    }

    @Test
    void listedPersonIsPlatformAdminFromTheFirstSignIn() throws Exception {
        String token = identity.signIn(new VerifiedEmployee("zhang.wei", "张伟", "AI 平台部")).token();

        assertThat(identity.resolveSession(token)).contains(new SessionPrincipal("zhang.wei", "张伟", true));
        configureWorkspace(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user").value("zhang.wei"))
                .andExpect(jsonPath("$.workspaceName").value(RISK));
    }

    @Test
    void unlistedNewEmployeeIsAnOrdinaryMember() throws Exception {
        String token = identity.signIn(new VerifiedEmployee("zhao.min", "赵敏", "研发 · 搜索组")).token();

        assertThat(identity.resolveSession(token)).contains(new SessionPrincipal("zhao.min", "赵敏", false));
        configureWorkspace(token).andExpect(status().isForbidden());
    }

    @Test
    void laterSignInsKeepThePlatformRoleAlreadyOnRecord() throws Exception {
        identity.signIn(new VerifiedEmployee("zhang.wei", "张伟", "AI 平台部"));
        jdbc.update("UPDATE identity_user SET platform_role = 'MEMBER' WHERE account = 'zhang.wei'");

        String token = identity.signIn(new VerifiedEmployee("zhang.wei", "张伟", "AI 平台部")).token();

        assertThat(identity.resolveSession(token)).contains(new SessionPrincipal("zhang.wei", "张伟", false));
        configureWorkspace(token).andExpect(status().isForbidden());
    }

    /** The context and database are shared with other test classes: leave no enrolment behind either way. */
    @AfterEach
    void forgetPeopleUnderTest() {
        for (String account : new String[] {"zhang.wei", "zhao.min"}) {
            jdbc.update("DELETE FROM identity_session WHERE account = ?", account);
            jdbc.update("DELETE FROM identity_user WHERE account = ?", account);
        }
    }

    private ResultActions configureWorkspace(String token) throws Exception {
        return mockMvc.perform(post("/opik/auth-session")
                .cookie(new Cookie("sessionToken", token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"workspaceName\":\"" + RISK + "\",\"path\":\"/v1/private/workspaces/configurations\","
                        + "\"requiredPermissions\":[\"workspace_settings_configure\"]}"));
    }
}
