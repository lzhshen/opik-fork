package com.opik.enterprise.usage.north.remote;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.north.remote.AccessFixtures;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * US-ADM-02 AC-7: with CAP-USAGE unavailable the usage queries say so (no 500), and the rest of the admin overview
 * answers as usual.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub", "enterprise.usage.source=unavailable"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class UsageUnavailableTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    String zhangWei;
    String liNa;

    @BeforeEach
    void seed() {
        jdbc.update("DELETE FROM workspace_daily_usage");
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        AccessFixtures fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
        zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        liNa = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
    }

    @Test
    void ac7TheUsageQueriesAnswerUnavailableInsteadOfFailing() throws Exception {
        get(zhangWei, "/enterprise-api/usage/daily-spans?days=30")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.points").isEmpty());
        get(zhangWei, "/enterprise-api/usage/workspaces")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.workspaces").isEmpty());
        get(liNa, "/enterprise-api/usage/workspaces/rd-agent-platform")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.spans").doesNotExist());
    }

    @Test
    void ac7TheRestOfTheOverviewAnswersAsUsual() throws Exception {
        get(zhangWei, "/enterprise-api/workspaces/summary")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeCount").value(3));
        get(zhangWei, "/enterprise-api/service-accounts/summary").andExpect(status().isOk());
    }

    ResultActions get(String sessionToken, String path) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.get(path).cookie(new Cookie("sessionToken", sessionToken)));
    }
}
