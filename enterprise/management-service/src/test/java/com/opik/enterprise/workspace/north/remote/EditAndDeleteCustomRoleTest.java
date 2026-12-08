package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RISK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.pl.CustomRoleDeleted;
import com.opik.enterprise.workspace.pl.CustomRoleRevised;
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
 * US-ROLE-03: a platform admin edits or deletes the custom role 「评测员」 (Annotate plus dataset_view,
 * experiment_view, prompt_view) that 林悦 holds in risk-llm-eval. Real MySQL with fixtures.md's workspaces; people sign
 * in through the identity context like a real login; Opik's permission check arrives through its callback.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@RecordApplicationEvents
@Import(MySqlTestcontainer.class)
class EditAndDeleteCustomRoleTest {

    static final String ROLES = "/enterprise-api/roles";

    static final String EVALUATOR = """
            {"name":"评测员","description":"在标注的基础上，可查看数据集、实验和提示词。","baseRole":"annotate",
             "added":["dataset_view","experiment_view","prompt_view"],"removed":[]}""";

    static final String EVALUATOR_WITHOUT_PROMPTS = """
            {"name":"评测员","description":"在标注的基础上，可查看数据集、实验和提示词。","baseRole":"annotate",
             "added":["dataset_view","experiment_view"],"removed":[]}""";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    ApplicationEvents events;

    AccessFixtures fixtures;

    String evaluatorId;
    String zhangWei;

    @BeforeEach
    void seed() throws Exception {
        // One Spring context shares the schema: start every case from fixtures.md plus 林悦 as 「评测员」 only.
        cleanUp();
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
        zhangWei = fixtures.signIn("zhang.wei");
        mockMvc.perform(as(zhangWei, post(ROLES)).contentType(MediaType.APPLICATION_JSON).content(EVALUATOR))
                .andExpect(status().isCreated());
        evaluatorId = jdbc.queryForObject("SELECT id FROM workspace_role WHERE name = '评测员'", String.class);
        fixtures.member(RISK, "lin.yue", evaluatorId);
        events.clear();
    }

    @AfterEach
    void cleanUp() {
        // Other tests share this schema and know nothing of custom roles.
        jdbc.update("DELETE FROM workspace_member WHERE role_id IN "
                + "(SELECT id FROM workspace_role WHERE kind = 'CUSTOM')");
        jdbc.update("DELETE FROM workspace_role WHERE kind = 'CUSTOM'");
    }

    @Test
    void ac2SavingEvaluatorWithoutPromptViewTakesItFromLinYueAtOnce() throws Exception {
        String linYue = fixtures.signIn("lin.yue");
        myPermissions(linYue).andExpect(jsonPath("$.permissions").value(hasItem("prompt_view")));
        callback(linYue, "/v1/private/prompts", "prompt_view").andExpect(status().isOk());

        revise(zhangWei, evaluatorId, EVALUATOR_WITHOUT_PROMPTS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(evaluatorId))
                .andExpect(jsonPath("$.name").value("评测员"))
                .andExpect(jsonPath("$.memberCount").value(1))
                .andExpect(jsonPath("$.permissions").value(not(hasItem("prompt_view"))));

        mockMvc.perform(as(zhangWei, get(ROLES)))
                .andExpect(jsonPath("$.roles[?(@.id == '" + evaluatorId + "')].permissions[*]").value(
                        containsInAnyOrder("project_data_view", "trace_span_thread_annotate",
                                "annotation_queue_view", "annotation_queue_annotate", "dataset_view",
                                "experiment_view")));
        assertThat(adjustments()).containsExactlyInAnyOrder(
                Map.of("permission", "dataset_view", "adjustment", "ADDED"),
                Map.of("permission", "experiment_view", "adjustment", "ADDED"));
        assertThat(events.stream(CustomRoleRevised.class)).singleElement().satisfies(event -> {
            assertThat(event.roleId()).isEqualTo(evaluatorId);
            assertThat(event.roleName()).isEqualTo("评测员");
            assertThat(event.baseRoleId()).isEqualTo("annotate");
            assertThat(event.operatorAccount()).isEqualTo("zhang.wei");
            assertThat(event.occurredAt()).isNotNull();
        });

        // No new sign-in: her very next requests follow the saved role.
        myPermissions(linYue).andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions").value(not(hasItem("prompt_view"))))
                .andExpect(jsonPath("$.permissions").value(hasItem("dataset_view")));
        Map<String, Object> before = snapshot();
        callback(linYue, "/v1/private/prompts", "prompt_view").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.user").doesNotExist());
        callback(linYue, "/v1/private/datasets", "dataset_view").andExpect(status().isOk())
                .andExpect(jsonPath("$.user").value("lin.yue"));
        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void ac3EvaluatorCannotBeDeletedWhileLinYueHoldsItAndNothingChanges() throws Exception {
        Map<String, Object> before = snapshot();

        mockMvc.perform(as(zhangWei, delete(ROLES + "/{roleId}", evaluatorId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROLE_IN_USE"))
                .andExpect(jsonPath("$.memberCount").value(1));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(CustomRoleDeleted.class)).isEmpty();
        mockMvc.perform(as(zhangWei, get(ROLES)))
                .andExpect(jsonPath("$.roles[*].name").value(hasItem("评测员")));
    }

    @Test
    void ac4OnceSunHaoMakesLinYueAnnotateZhangWeiDeletesEvaluatorAndItIsGoneEverywhere() throws Exception {
        String sunHao = fixtures.signIn("sun.hao", "孙浩", "风控部");
        mockMvc.perform(as(sunHao, put("/enterprise-api/workspaces/{name}/members/{account}/role", RISK, "lin.yue"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"roleId\":\"annotate\"}"))
                .andExpect(status().isOk());
        events.clear();

        mockMvc.perform(as(zhangWei, delete(ROLES + "/{roleId}", evaluatorId)))
                .andExpect(status().isNoContent());

        mockMvc.perform(as(zhangWei, get(ROLES)))
                .andExpect(jsonPath("$.roles[*].name").value(contains("Manage", "Write", "Annotate", "Read")));
        mockMvc.perform(as(sunHao, get("/enterprise-api/workspaces/{name}/roles", RISK)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name").value(contains("Manage", "Write", "Annotate", "Read")));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM workspace_role WHERE id = ?", Integer.class,
                evaluatorId)).isZero();
        assertThat(adjustments()).isEmpty();
        assertThat(events.stream(CustomRoleDeleted.class)).singleElement().satisfies(event -> {
            assertThat(event.roleId()).isEqualTo(evaluatorId);
            assertThat(event.roleName()).isEqualTo("评测员");
            assertThat(event.baseRoleId()).isEqualTo("annotate");
            assertThat(event.operatorAccount()).isEqualTo("zhang.wei");
            assertThat(event.occurredAt()).isNotNull();
        });
    }

    @ParameterizedTest(name = "AC-5: renaming 评测员 to \"{0}\" is refused and the name stays")
    @ValueSource(strings = {"只读", "Read", "read", "复核员"})
    void ac5RenamingEvaluatorToATakenNameIsRefusedAndNothingChanges(String taken) throws Exception {
        mockMvc.perform(as(zhangWei, post(ROLES)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"复核员\",\"baseRole\":\"read\"}"))
                .andExpect(status().isCreated());
        events.clear();
        Map<String, Object> before = snapshot();

        revise(zhangWei, evaluatorId, EVALUATOR_WITHOUT_PROMPTS.replace("\"评测员\"", "\"" + taken + "\""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROLE_NAME_TAKEN"));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(jdbc.queryForObject("SELECT name FROM workspace_role WHERE id = ?", String.class, evaluatorId))
                .isEqualTo("评测员");
        assertThat(events.stream(CustomRoleRevised.class)).isEmpty();
    }

    @Test
    void ac5KeepingItsOwnNameWhileChangingTheDescriptionIsAllowed() throws Exception {
        revise(zhangWei, evaluatorId, EVALUATOR.replace("可查看数据集、实验和提示词。", "可查看数据集与实验。"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("评测员"))
                .andExpect(jsonPath("$.description").value("在标注的基础上，可查看数据集与实验。"));
    }

    @ParameterizedTest(name = "DoD: {0} cannot edit or delete 评测员 (403) and nothing changes")
    @ValueSource(strings = {"li.na", "sun.hao", "lin.yue"})
    void nonPlatformAdminsAreRefusedEditingOrDeletingWith403AndNothingChanges(String account) throws Exception {
        String session = fixtures.signIn(account);
        Map<String, Object> before = snapshot();

        revise(session, evaluatorId, EVALUATOR_WITHOUT_PROMPTS).andExpect(status().isForbidden());
        mockMvc.perform(as(session, delete(ROLES + "/{roleId}", evaluatorId))).andExpect(status().isForbidden());

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(CustomRoleRevised.class)).isEmpty();
        assertThat(events.stream(CustomRoleDeleted.class)).isEmpty();
    }

    @Test
    void signedOutRequestsAreRefusedEditingOrDeletingWith401AndNothingChanges() throws Exception {
        Map<String, Object> before = snapshot();

        revise(null, evaluatorId, EVALUATOR_WITHOUT_PROMPTS).andExpect(status().isUnauthorized());
        mockMvc.perform(delete(ROLES + "/{roleId}", evaluatorId)).andExpect(status().isUnauthorized());

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(CustomRoleRevised.class)).isEmpty();
        assertThat(events.stream(CustomRoleDeleted.class)).isEmpty();
    }

    @ParameterizedTest(name = "DoD: editing or deleting default role {0} is refused and nothing changes")
    @ValueSource(strings = {"manage", "write", "annotate", "read"})
    void defaultRolesStillCannotBeEditedOrDeleted(String roleId) throws Exception {
        Map<String, Object> before = snapshot();

        revise(zhangWei, roleId, EVALUATOR_WITHOUT_PROMPTS.replace("评测员", "新名称"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BUILT_IN_ROLE_IMMUTABLE"));
        mockMvc.perform(as(zhangWei, delete(ROLES + "/{roleId}", roleId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BUILT_IN_ROLE_IMMUTABLE"));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(CustomRoleRevised.class)).isEmpty();
        assertThat(events.stream(CustomRoleDeleted.class)).isEmpty();
    }

    private ResultActions revise(String session, String roleId, String body) throws Exception {
        return mockMvc.perform(as(session, put(ROLES + "/{roleId}", roleId))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions myPermissions(String session) throws Exception {
        return mockMvc.perform(as(session, get("/enterprise-api/workspaces/{name}/my-permissions", RISK)));
    }

    private ResultActions callback(String session, String path, String permission) throws Exception {
        String body = "{\"workspaceName\":\"" + RISK + "\",\"path\":\"" + path
                + "\",\"requiredPermissions\":[\"" + permission + "\"]}";
        return mockMvc.perform(as(session, post("/opik/auth-session"))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private List<Map<String, Object>> adjustments() {
        return jdbc.queryForList("SELECT permission, adjustment FROM workspace_role_adjustment WHERE role_id = ?",
                evaluatorId);
    }

    /** Everything the management service holds about roles and who holds them. */
    private Map<String, Object> snapshot() {
        return Map.of(
                "members", jdbc.queryForList("SELECT workspace_id, account, role_id FROM workspace_member "
                        + "ORDER BY workspace_id, account"),
                "roles", jdbc.queryForList("SELECT id, name, base_role_id, description FROM workspace_role "
                        + "ORDER BY id"),
                "adjustments", jdbc.queryForList("SELECT role_id, permission, adjustment "
                        + "FROM workspace_role_adjustment ORDER BY role_id, permission"));
    }

    private static MockHttpServletRequestBuilder as(String session, MockHttpServletRequestBuilder request) {
        return session == null ? request : request.cookie(new Cookie("sessionToken", session));
    }
}
