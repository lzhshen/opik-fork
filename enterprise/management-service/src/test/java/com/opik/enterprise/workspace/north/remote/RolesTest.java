package com.opik.enterprise.workspace.north.remote;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-ROLE-01 {@code listRoles}: the admin console's roles and permission matrix. Real MySQL with fixtures.md's
 * workspaces and memberships; people sign in through the identity context like a real login.
 */
@SpringBootTest(properties = "enterprise.identity.initial-platform-admins=zhang.wei")
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class RolesTest {

    static final String ROLES = "/enterprise-api/roles";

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
    void ac1APlatformAdminSeesTheFourDefaultRoles() throws Exception {
        mockMvc.perform(as(fixtures.signIn("zhang.wei"), get(ROLES)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[*].id").value(contains("manage", "write", "annotate", "read")))
                .andExpect(jsonPath("$.roles[*].name").value(contains("Manage", "Write", "Annotate", "Read")))
                .andExpect(jsonPath("$.roles[*].kind").value(everyItem(org.hamcrest.Matchers.is("BUILT_IN"))))
                .andExpect(jsonPath("$.roles[0].baseRole").value(nullValue()))
                .andExpect(jsonPath("$.roles[0].memberCount").isNumber())
                .andExpect(jsonPath("$.roles[0].workspaceCount").isNumber())
                .andExpect(jsonPath("$.roles[0].permissions", hasSize(41)));
    }

    private static MockHttpServletRequestBuilder as(String sessionToken, MockHttpServletRequestBuilder request) {
        return request.cookie(new Cookie("sessionToken", sessionToken));
    }
}
