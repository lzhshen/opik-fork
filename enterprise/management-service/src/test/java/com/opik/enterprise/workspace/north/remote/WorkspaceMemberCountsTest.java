package com.opik.enterprise.workspace.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-USR-01 {@code countWorkspacesOf}: how many workspaces each listed person is in, for the admin console's user list.
 * Archived workspaces do not count. Real MySQL with fixtures.md's workspaces and memberships.
 */
@SpringBootTest(properties = "enterprise.identity.initial-platform-admins=zhang.wei")
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class WorkspaceMemberCountsTest {

    static final String COUNTS = "/enterprise-api/workspaces/member-counts";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    AccessFixtures fixtures;

    @BeforeEach
    void seed() {
        // One Spring context shares the schema: start every case from fixtures.md as written.
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
    }

    @Test
    void withoutALiveSessionTheCountsAreRefusedWith401AndNothingChanges() throws Exception {
        int membersBefore = count("workspace_member");

        mockMvc.perform(get(COUNTS).param("accounts", "li.na")).andExpect(status().isUnauthorized());
        mockMvc.perform(as("not-a-session", get(COUNTS).param("accounts", "li.na")))
                .andExpect(status().isUnauthorized());

        assertThat(count("workspace_member")).isEqualTo(membersBefore);
    }

    @Test
    void anOrdinaryMemberIsRefusedTheCountsWith403AndNothingChanges() throws Exception {
        int membersBefore = count("workspace_member");

        mockMvc.perform(as(fixtures.signIn("li.na"), get(COUNTS).param("accounts", "li.na")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PLATFORM_ADMIN_ONLY"));

        assertThat(count("workspace_member")).isEqualTo(membersBefore);
    }

    @ParameterizedTest(name = "AC-3: {0} is in {1} workspaces")
    @CsvSource({"li.na, 2", "zhao.min, 0", "gao.peng, 0", "chen.jing, 1"})
    void ac3APlatformAdminSeesHowManyWorkspacesEachPersonIsIn(String account, int workspaces) throws Exception {
        mockMvc.perform(as(fixtures.signIn("zhang.wei"),
                        get(COUNTS).param("accounts", "li.na", "zhao.min", "gao.peng", "chen.jing")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['" + account + "']").value(workspaces));
    }

    @Test
    void ac6AnArchivedWorkspaceIsNotCounted() throws Exception {
        fixtures.setStatus(AccessFixtures.CS, "ARCHIVED");

        mockMvc.perform(as(fixtures.signIn("zhang.wei"), get(COUNTS).param("accounts", "li.na", "chen.jing")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['li.na']").value(1))
                .andExpect(jsonPath("$['chen.jing']").value(0));
    }

    @Test
    void withoutAccountsTheAnswerIsEmpty() throws Exception {
        mockMvc.perform(as(fixtures.signIn("zhang.wei"), get(COUNTS)))
                .andExpect(status().isOk())
                .andExpect(content().json("{}", true));
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private static MockHttpServletRequestBuilder as(String sessionToken, MockHttpServletRequestBuilder request) {
        return request.cookie(new Cookie("sessionToken", sessionToken));
    }
}
