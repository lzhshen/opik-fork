package com.opik.enterprise.workspace.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-WS-01 through {@code /enterprise-api/workspaces}: the admin console's workspace list and creating a workspace.
 * Real MySQL with fixtures.md data; people sign in like a real login.
 */
@SpringBootTest(properties = "enterprise.identity.initial-platform-admins=zhang.wei")
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class WorkspacesTest {

    static final String WORKSPACES = "/enterprise-api/workspaces";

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
    void ac1AnOrdinaryMemberIsRefusedTheListAndCreatingWith403AndNothingChanges() throws Exception {
        String liNa = fixtures.signIn("li.na");
        int workspacesBefore = count("workspace");
        int membersBefore = count("workspace_member");

        mockMvc.perform(as(liNa, get(WORKSPACES))).andExpect(status().isForbidden());
        mockMvc.perform(as(liNa, create("{\"name\":\"rd-search-team\",\"firstManagerAccount\":\"li.na\"}")))
                .andExpect(status().isForbidden());

        assertThat(count("workspace")).isEqualTo(workspacesBefore);
        assertThat(count("workspace_member")).isEqualTo(membersBefore);
    }

    @Test
    void ac1WithoutASessionTheListAndCreatingAreRefusedWith401AndNothingChanges() throws Exception {
        int workspacesBefore = count("workspace");

        mockMvc.perform(get(WORKSPACES)).andExpect(status().isUnauthorized());
        mockMvc.perform(as("not-a-session", get(WORKSPACES))).andExpect(status().isUnauthorized());
        mockMvc.perform(create("{\"name\":\"rd-search-team\"}")).andExpect(status().isUnauthorized());

        assertThat(count("workspace")).isEqualTo(workspacesBefore);
    }

    @Test
    void ac1APlatformAdminIsLetIn() throws Exception {
        mockMvc.perform(as(fixtures.signIn("zhang.wei"), get(WORKSPACES))).andExpect(status().isOk());
    }

    static MockHttpServletRequestBuilder create(String body) {
        return post(WORKSPACES).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    static MockHttpServletRequestBuilder as(String sessionToken, MockHttpServletRequestBuilder request) {
        return request.cookie(new Cookie("sessionToken", sessionToken));
    }

    int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }
}
