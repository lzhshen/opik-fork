package com.opik.enterprise.workspace.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.pl.CustomRoleCreated;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
                .andExpect(jsonPath("$.roles[0].description").value(nullValue()));

        assertThat(jdbc.queryForObject("SELECT base_role_id FROM workspace_role WHERE name = '评测员'", String.class))
                .isEqualTo("annotate");
        assertThat(events.stream(CustomRoleCreated.class)).singleElement().satisfies(event -> {
            assertThat(event.roleName()).isEqualTo("评测员");
            assertThat(event.baseRoleId()).isEqualTo("annotate");
            assertThat(event.operatorAccount()).isEqualTo("zhang.wei");
            assertThat(event.occurredAt()).isNotNull();
        });
    }

    @ParameterizedTest(name = "AC-3: adding {0} directly through the API is refused and nothing is stored")
    @ValueSource(strings = {"workspace_settings_configure", "ai_provider_update", "member_manage",
            "service_account_manage", "original_data_view", "annotation_queue_results_export", "no_such_permission"})
    void ac3AWorkspaceManagementNotEnabledOrUnknownNameIsRefusedAndNothingIsStored(String permission)
            throws Exception {
        String admin = fixtures.signIn("zhang.wei");
        List<Map<String, Object>> before = storedRoles();

        create(admin, "{\"name\":\"越权\",\"baseRole\":\"write\",\"added\":[\"" + permission + "\"]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PERMISSION_NOT_ADJUSTABLE"));
        create(admin, "{\"name\":\"越权\",\"baseRole\":\"write\",\"removed\":[\"" + permission + "\"]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PERMISSION_NOT_ADJUSTABLE"));

        assertThat(storedRoles()).isEqualTo(before);
        assertThat(events.stream(CustomRoleCreated.class)).isEmpty();
    }

    @Test
    void ac3AllFourWorkspaceManagementNamesTogetherAreRefused() throws Exception {
        String admin = fixtures.signIn("zhang.wei");
        List<Map<String, Object>> before = storedRoles();

        create(admin, """
                {"name":"越权","baseRole":"write","added":["workspace_settings_configure","ai_provider_update",
                 "member_manage","service_account_manage"]}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PERMISSION_NOT_ADJUSTABLE"));

        assertThat(storedRoles()).isEqualTo(before);
    }

    @ParameterizedTest(name = "AC-3: base role \"{0}\" is refused and nothing is stored")
    @ValueSource(strings = {"manage", "no-such-role", ""})
    void ac3OnlyWriteAnnotateOrReadCanBeTheBaseRole(String baseRole) throws Exception {
        String admin = fixtures.signIn("zhang.wei");
        List<Map<String, Object>> before = storedRoles();

        create(admin, "{\"name\":\"超管\",\"baseRole\":\"" + baseRole + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_BASE_ROLE"));
        create(admin, "{\"name\":\"超管\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_BASE_ROLE"));

        assertThat(storedRoles()).isEqualTo(before);
    }

    @ParameterizedTest(name = "AC-4: name \"{0}\" is refused as required")
    @ValueSource(strings = {"", "   "})
    void ac4AnEmptyNameIsRefusedAndNothingIsStored(String name) throws Exception {
        String admin = fixtures.signIn("zhang.wei");
        List<Map<String, Object>> before = storedRoles();

        create(admin, "{\"name\":\"" + name + "\",\"baseRole\":\"read\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ROLE_NAME_REQUIRED"));

        assertThat(storedRoles()).isEqualTo(before);
        assertThat(events.stream(CustomRoleCreated.class)).isEmpty();
    }

    @ParameterizedTest(name = "AC-4: \"{0}\" is taken by a default role")
    @ValueSource(strings = {"读写", "Write", "管理", "Manage", "标注", "Annotate", "只读", "Read", "write"})
    void ac4ADefaultRolesNameIsRefusedAsTakenAndNothingIsStored(String name) throws Exception {
        String admin = fixtures.signIn("zhang.wei");
        List<Map<String, Object>> before = storedRoles();

        create(admin, "{\"name\":\"" + name + "\",\"baseRole\":\"read\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROLE_NAME_TAKEN"));

        assertThat(storedRoles()).isEqualTo(before);
        assertThat(events.stream(CustomRoleCreated.class)).isEmpty();
    }

    @Test
    void ac4AnExistingCustomRolesNameIsRefusedAsTakenAndNothingMoreIsStored() throws Exception {
        String admin = fixtures.signIn("zhang.wei");
        create(admin, EVALUATOR).andExpect(status().isCreated());
        List<Map<String, Object>> before = storedRoles();
        events.clear();

        create(admin, "{\"name\":\" 评测员 \",\"baseRole\":\"read\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROLE_NAME_TAKEN"));

        assertThat(storedRoles()).isEqualTo(before);
        assertThat(events.stream(CustomRoleCreated.class)).isEmpty();
    }

    @Test
    void ac4ANameLongerThan64CharactersIsRefusedAndNothingIsStored() throws Exception {
        String admin = fixtures.signIn("zhang.wei");
        List<Map<String, Object>> before = storedRoles();

        create(admin, "{\"name\":\"" + "评".repeat(65) + "\",\"baseRole\":\"read\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ROLE_NAME_TOO_LONG"));

        assertThat(storedRoles()).isEqualTo(before);
    }

    @Test
    void anOrdinaryMemberIsRefusedWith403AndNothingIsStored() throws Exception {
        String liNa = fixtures.signIn("li.na");
        List<Map<String, Object>> before = storedRoles();

        create(liNa, EVALUATOR)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PLATFORM_ADMIN_ONLY"));

        assertThat(storedRoles()).isEqualTo(before);
        assertThat(events.stream(CustomRoleCreated.class)).isEmpty();
    }

    @Test
    void withoutALiveSessionCreatingIsRefusedWith401AndNothingIsStored() throws Exception {
        List<Map<String, Object>> before = storedRoles();

        mockMvc.perform(post(ROLES).contentType(MediaType.APPLICATION_JSON).content(EVALUATOR))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        create("not-a-session", EVALUATOR).andExpect(status().isUnauthorized());

        assertThat(storedRoles()).isEqualTo(before);
        assertThat(events.stream(CustomRoleCreated.class)).isEmpty();
    }

    @Test
    void theDefaultRolesStayFirstAndStillCannotBeChangedOrDeletedOnceCustomRolesExist() throws Exception {
        String admin = fixtures.signIn("zhang.wei");
        create(admin, EVALUATOR).andExpect(status().isCreated());
        create(admin, "{\"name\":\"复核员\",\"baseRole\":\"read\",\"added\":[\"trace_span_thread_annotate\"]}")
                .andExpect(status().isCreated());

        mockMvc.perform(as(admin, get(ROLES)))
                .andExpect(jsonPath("$.roles[*].name")
                        .value(contains("Manage", "Write", "Annotate", "Read", "评测员", "复核员")));
        mockMvc.perform(as(admin, put(ROLES + "/write")
                        .contentType(MediaType.APPLICATION_JSON).content("{}")))
                .andExpect(status().isConflict());
        mockMvc.perform(as(admin, delete(ROLES + "/read")))
                .andExpect(status().isConflict());
    }

    private List<Map<String, Object>> storedRoles() {
        return jdbc.queryForList("SELECT r.id, r.name, r.kind, a.permission, a.adjustment FROM workspace_role r"
                + " LEFT JOIN workspace_role_adjustment a ON a.role_id = r.id ORDER BY r.id, a.permission");
    }

    private ResultActions create(String sessionToken, String body) throws Exception {
        return mockMvc.perform(as(sessionToken, post(ROLES).contentType(MediaType.APPLICATION_JSON).content(body)));
    }

    private static MockHttpServletRequestBuilder as(String sessionToken, MockHttpServletRequestBuilder request) {
        return request.cookie(new Cookie("sessionToken", sessionToken));
    }
}
