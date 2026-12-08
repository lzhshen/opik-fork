package com.opik.enterprise.workspace.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.pl.CustomRoleCreated;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-ROLE-02 {@code createCustomRole}: a platform admin defines a custom role from Write, Annotate or Read. Real MySQL
 * with fixtures.md's workspaces and memberships; people sign in through the identity context like a real login.
 */
@SpringBootTest(properties = "enterprise.identity.initial-platform-admins=zhang.wei")
@AutoConfigureMockMvc
@RecordApplicationEvents
@Import(MySqlTestcontainer.class)
class CustomRolesTest {

    static final String ROLES = "/enterprise-api/roles";

    static final String EVALUATOR = """
            {"name":"评测员","description":"在标注的基础上，可查看数据集、实验和提示词。","baseRole":"annotate",
             "added":["dataset_view","experiment_view","prompt_view"],"removed":[]}""";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    ApplicationEvents events;

    AccessFixtures fixtures;

    @BeforeEach
    void seed() {
        // One Spring context shares the schema: start every case from fixtures.md and the four built-in roles only.
        dropCustomRoles();
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
        events.clear();
    }

    @AfterEach
    void dropCustomRoles() {
        jdbc.update("DELETE FROM workspace_role WHERE kind = 'CUSTOM'");
    }

    @Test
    void ac1APlatformAdminCreatesEvaluatorFromAnnotateAndItIsListedAfterTheDefaultRoles() throws Exception {
        String admin = fixtures.signIn("zhang.wei");

        create(admin, EVALUATOR)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("评测员"))
                .andExpect(jsonPath("$.kind").value("CUSTOM"))
                .andExpect(jsonPath("$.baseRole").value("annotate"));

        mockMvc.perform(as(admin, get(ROLES)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[*].name").value(contains("Manage", "Write", "Annotate", "Read", "评测员")))
                .andExpect(jsonPath("$.roles[4].kind").value("CUSTOM"))
                .andExpect(jsonPath("$.roles[4].baseRole").value("annotate"))
                .andExpect(jsonPath("$.roles[4].description").value("在标注的基础上，可查看数据集、实验和提示词。"))
                .andExpect(jsonPath("$.roles[4].memberCount").value(0))
                .andExpect(jsonPath("$.roles[4].workspaceCount").value(0))
                .andExpect(jsonPath("$.roles[4].permissions").value(containsInAnyOrder("project_data_view",
                        "trace_span_thread_annotate", "annotation_queue_view", "annotation_queue_annotate",
                        "dataset_view", "experiment_view", "prompt_view")))
                .andExpect(jsonPath("$.roles[0].description").value(org.hamcrest.Matchers.nullValue()));

        assertThat(jdbc.queryForObject("SELECT base_role_id FROM workspace_role WHERE name = '评测员'", String.class))
                .isEqualTo("annotate");
        assertThat(events.stream(CustomRoleCreated.class)).singleElement().satisfies(event -> {
            assertThat(event.roleName()).isEqualTo("评测员");
            assertThat(event.baseRoleId()).isEqualTo("annotate");
            assertThat(event.operatorAccount()).isEqualTo("zhang.wei");
            assertThat(event.occurredAt()).isNotNull();
        });
    }

    private ResultActions create(String sessionToken, String body) throws Exception {
        return mockMvc.perform(as(sessionToken, post(ROLES).contentType(MediaType.APPLICATION_JSON).content(body)));
    }

    private static MockHttpServletRequestBuilder as(String sessionToken, MockHttpServletRequestBuilder request) {
        return request.cookie(new Cookie("sessionToken", sessionToken));
    }
}
