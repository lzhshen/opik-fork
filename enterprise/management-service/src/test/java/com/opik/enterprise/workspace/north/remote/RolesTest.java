package com.opik.enterprise.workspace.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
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

    @ParameterizedTest(name = "AC-2: {0} is used by {1} members in {2} workspaces")
    @CsvSource({"manage, 3, 3", "write, 2, 2", "annotate, 1, 1", "read, 1, 1"})
    void ac2UsageIsCountedByMembership(String roleId, int members, int workspaces) throws Exception {
        mockMvc.perform(as(fixtures.signIn("zhang.wei"), get(ROLES)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[?(@.id == '" + roleId + "')].memberCount").value(contains(members)))
                .andExpect(jsonPath("$.roles[?(@.id == '" + roleId + "')].workspaceCount")
                        .value(contains(workspaces)));
    }

    @Test
    void ac2SomeoneHoldingTheSameRoleInTwoWorkspacesCountsTwiceAndAnUnusedRoleCountsZero() throws Exception {
        jdbc.update("DELETE FROM workspace_member");
        fixtures.member(AccessFixtures.RD, "li.na", "write");
        fixtures.member(AccessFixtures.CS, "li.na", "write");
        fixtures.setStatus(AccessFixtures.CS, "ARCHIVED");

        mockMvc.perform(as(fixtures.signIn("zhang.wei"), get(ROLES)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[?(@.id == 'write')].memberCount").value(contains(2)))
                .andExpect(jsonPath("$.roles[?(@.id == 'write')].workspaceCount").value(contains(2)))
                .andExpect(jsonPath("$.roles[?(@.id == 'read')].memberCount").value(contains(0)))
                .andExpect(jsonPath("$.roles[?(@.id == 'read')].workspaceCount").value(contains(0)));
    }

    @Test
    void ac3ThePermissionMatrixFollowsRuleOne() throws Exception {
        mockMvc.perform(as(fixtures.signIn("zhang.wei"), get(ROLES)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions", hasSize(41)))
                .andExpect(jsonPath("$.permissions[*].name",
                        not(hasItems("original_data_view", "annotation_queue_results_export"))))
                .andExpect(jsonPath("$.permissions[?(@.group == 'OBSERVABILITY')]", hasSize(14)))
                .andExpect(jsonPath("$.permissions[?(@.group == 'DEVELOPMENT')]", hasSize(8)))
                .andExpect(jsonPath("$.permissions[?(@.group == 'EVALUATION')]", hasSize(11)))
                .andExpect(jsonPath("$.permissions[?(@.group == 'PRODUCTION')]", hasSize(4)))
                .andExpect(jsonPath("$.permissions[?(@.group == 'WORKSPACE_MANAGEMENT')].name").value(
                        containsInAnyOrder("workspace_settings_configure", "ai_provider_update", "member_manage",
                                "service_account_manage")))
                .andExpect(jsonPath("$.permissions[?(@.own == true)].name").value(containsInAnyOrder(
                        "playground_use", "online_evaluation_rule_view", "alert_view", "member_manage",
                        "service_account_manage")))
                .andExpect(jsonPath("$.permissions[?(@.managementOnly == true)]", hasSize(4)))
                .andExpect(jsonPath("$.permissions[1].name").value("project_create"))
                .andExpect(jsonPath("$.roles[?(@.id == 'manage')].permissions[*]", hasSize(41)))
                .andExpect(jsonPath("$.roles[?(@.id == 'write')].permissions[*]", hasSize(37)))
                .andExpect(jsonPath("$.roles[?(@.id == 'write')].permissions[*]",
                        not(hasItems("member_manage"))))
                .andExpect(jsonPath("$.roles[?(@.id == 'annotate')].permissions[*]").value(containsInAnyOrder(
                        "project_data_view", "trace_span_thread_annotate", "annotation_queue_view",
                        "annotation_queue_annotate")))
                .andExpect(jsonPath("$.roles[?(@.id == 'read')].permissions[*]").value(containsInAnyOrder(
                        "project_data_view", "dashboard_view", "generative_ui_view", "prompt_view",
                        "optimization_run_view", "dataset_view", "experiment_view", "annotation_queue_view",
                        "online_evaluation_rule_view", "alert_view")));
    }

    @ParameterizedTest(name = "AC-4: changing or deleting {0} is refused and nothing changes")
    @ValueSource(strings = {"manage", "write", "annotate", "read"})
    void ac4ChangingOrDeletingADefaultRoleIsRefusedAndNothingChanges(String roleId) throws Exception {
        String admin = fixtures.signIn("zhang.wei");
        List<Map<String, Object>> rolesBefore = rows("SELECT * FROM workspace_role ORDER BY id");
        List<Map<String, Object>> membersBefore = rows("SELECT * FROM workspace_member ORDER BY workspace_id, account");

        mockMvc.perform(as(admin, put(ROLES + "/" + roleId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Renamed\",\"permissions\":[\"project_data_view\"]}")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BUILT_IN_ROLE_IMMUTABLE"));
        mockMvc.perform(as(admin, delete(ROLES + "/" + roleId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BUILT_IN_ROLE_IMMUTABLE"));

        assertThat(rows("SELECT * FROM workspace_role ORDER BY id")).isEqualTo(rolesBefore);
        assertThat(rows("SELECT * FROM workspace_member ORDER BY workspace_id, account")).isEqualTo(membersBefore);
    }

    @Test
    void changingOrDeletingARoleThatDoesNotExistAnswers404() throws Exception {
        String admin = fixtures.signIn("zhang.wei");

        mockMvc.perform(as(admin, put(ROLES + "/no-such-role").contentType(MediaType.APPLICATION_JSON)
                        .content("{}")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ROLE_NOT_FOUND"));
        mockMvc.perform(as(admin, delete(ROLES + "/no-such-role")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ROLE_NOT_FOUND"));
    }

    @Test
    void ac5AnOrdinaryMemberIsRefusedEveryRoleEndpointWith403AndNothingChanges() throws Exception {
        String liNa = fixtures.signIn("li.na");
        List<Map<String, Object>> rolesBefore = rows("SELECT * FROM workspace_role ORDER BY id");

        mockMvc.perform(as(liNa, get(ROLES)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PLATFORM_ADMIN_ONLY"));
        mockMvc.perform(as(liNa, put(ROLES + "/write").contentType(MediaType.APPLICATION_JSON).content("{}")))
                .andExpect(status().isForbidden());
        mockMvc.perform(as(liNa, delete(ROLES + "/write"))).andExpect(status().isForbidden());

        assertThat(rows("SELECT * FROM workspace_role ORDER BY id")).isEqualTo(rolesBefore);
    }

    @Test
    void ac5WithoutALiveSessionEveryRoleEndpointIsRefusedWith401AndNothingChanges() throws Exception {
        List<Map<String, Object>> rolesBefore = rows("SELECT * FROM workspace_role ORDER BY id");

        mockMvc.perform(get(ROLES))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(as("not-a-session", get(ROLES))).andExpect(status().isUnauthorized());
        mockMvc.perform(put(ROLES + "/read").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete(ROLES + "/read")).andExpect(status().isUnauthorized());

        assertThat(rows("SELECT * FROM workspace_role ORDER BY id")).isEqualTo(rolesBefore);
    }

    private List<Map<String, Object>> rows(String sql) {
        return jdbc.queryForList(sql);
    }

    private static MockHttpServletRequestBuilder as(String sessionToken, MockHttpServletRequestBuilder request) {
        return request.cookie(new Cookie("sessionToken", sessionToken));
    }
}
