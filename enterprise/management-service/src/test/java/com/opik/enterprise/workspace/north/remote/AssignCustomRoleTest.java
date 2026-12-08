package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RISK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.pl.MemberRoleChanged;
import com.opik.enterprise.workspace.pl.MembersAdded;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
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
 * US-ROLE-04: a workspace manager gives a member the custom role 「评测员」 a platform admin made from Annotate, and
 * what the member may do follows it everywhere. Real MySQL with fixtures.md's workspaces; 林悦 is a member of
 * risk-llm-eval, 孙浩 its manager; people sign in through the identity context like a real login.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@RecordApplicationEvents
@Import(MySqlTestcontainer.class)
class AssignCustomRoleTest {

    static final String DESCRIPTION = "在标注的基础上，可查看数据集、实验和提示词。";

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

    String evaluatorId;
    String sunHao;

    @BeforeEach
    void seed() throws Exception {
        // One Spring context shares the schema: start every case from fixtures.md plus 「评测员」 only.
        cleanUp();
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
        fixtures.member(RISK, "lin.yue", "annotate");
        mockMvc.perform(as(fixtures.signIn("zhang.wei"), post("/enterprise-api/roles"))
                        .contentType(MediaType.APPLICATION_JSON).content(EVALUATOR))
                .andExpect(status().isCreated());
        evaluatorId = jdbc.queryForObject("SELECT id FROM workspace_role WHERE name = '评测员'", String.class);
        sunHao = fixtures.signIn("sun.hao", "孙浩", "风控部");
        events.clear();
    }

    @AfterEach
    void cleanUp() {
        // Other tests share this schema and know nothing of service accounts or custom roles.
        jdbc.update("DELETE FROM service_account_api_key");
        jdbc.update("DELETE FROM service_account");
        jdbc.update("DELETE FROM workspace_member WHERE role_id IN "
                + "(SELECT id FROM workspace_role WHERE kind = 'CUSTOM')");
        jdbc.update("DELETE FROM workspace_role WHERE kind = 'CUSTOM'");
    }

    @Test
    void ac1TheManagerAndThePlatformAdminGetTheDefaultRolesThenEvaluator() throws Exception {
        for (String session : List.of(sunHao, fixtures.signIn("zhang.wei"))) {
            workspaceRoles(session, RISK)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].name").value(contains("Manage", "Write", "Annotate", "Read", "评测员")))
                    .andExpect(jsonPath("$[*].kind").value(contains("BUILT_IN", "BUILT_IN", "BUILT_IN", "BUILT_IN",
                            "CUSTOM")))
                    .andExpect(jsonPath("$[4].id").value(evaluatorId))
                    .andExpect(jsonPath("$[4].description").value(DESCRIPTION))
                    .andExpect(jsonPath("$[0].description").doesNotExist())
                    .andExpect(jsonPath("$[4].memberCount").doesNotExist());
        }
    }

    @Test
    void ac1NonManagersOutsidersAndSignedOutPeopleCannotListTheRolesAndNothingChanges() throws Exception {
        Map<String, Object> before = snapshot();

        workspaceRoles(fixtures.signIn("lin.yue"), RISK).andExpect(status().isForbidden());
        workspaceRoles(fixtures.signIn("li.na"), RISK).andExpect(status().isForbidden());
        workspaceRoles(null, RISK).andExpect(status().isUnauthorized());

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void ac2TheManagerMakesLinYueAnEvaluatorAndHerPermissionsFollowIt() throws Exception {
        mockMvc.perform(as(sunHao, put("/enterprise-api/workspaces/{name}/members/{account}/role", RISK, "lin.yue"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"roleId\":\"" + evaluatorId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roleId").value(evaluatorId))
                .andExpect(jsonPath("$.roleName").value("评测员"));

        mockMvc.perform(as(sunHao, get("/enterprise-api/workspaces/{name}/members", RISK)))
                .andExpect(jsonPath("$[?(@.account == 'lin.yue')].roleName").value(contains("评测员")));
        assertThat(events.stream(MemberRoleChanged.class)).singleElement().satisfies(event -> {
            assertThat(event.newRoleId()).isEqualTo(evaluatorId);
            assertThat(event.operatorAccount()).isEqualTo("sun.hao");
        });
        String linYue = fixtures.signIn("lin.yue");
        for (String path : List.of("my-permissions", "permissions")) {
            mockMvc.perform(as(linYue, get("/enterprise-api/workspaces/{name}/" + path, RISK)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.roleId").value(evaluatorId))
                    .andExpect(jsonPath("$.role").value("评测员"))
                    .andExpect(jsonPath("$.roleDescription").value(DESCRIPTION))
                    .andExpect(jsonPath("$.permissions").value(containsInAnyOrder("project_data_view",
                            "trace_span_thread_annotate", "annotation_queue_view", "annotation_queue_annotate",
                            "dataset_view", "experiment_view", "prompt_view")));
        }
    }

    @Test
    void ac1ANewMemberCanJoinAsAnEvaluator() throws Exception {
        mockMvc.perform(as(sunHao, post("/enterprise-api/workspaces/{name}/members", RISK))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accounts\":[\"wu.qiang\"],\"roleId\":\"" + evaluatorId + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].roleId").value(evaluatorId))
                .andExpect(jsonPath("$[0].roleName").value("评测员"));

        assertThat(events.stream(MembersAdded.class)).singleElement()
                .satisfies(event -> assertThat(event.roleId()).isEqualTo(evaluatorId));
    }

    @Test
    void ac4ABuiltInRoleHasNoDescriptionToShow() throws Exception {
        for (String path : List.of("my-permissions", "permissions")) {
            mockMvc.perform(as(sunHao, get("/enterprise-api/workspaces/{name}/" + path, RISK)))
                    .andExpect(jsonPath("$.role").value("Manage"))
                    .andExpect(jsonPath("$.roleDescription").doesNotExist());
        }
    }

    private ResultActions workspaceRoles(String session, String workspace) throws Exception {
        return mockMvc.perform(as(session, get("/enterprise-api/workspaces/{name}/roles", workspace)));
    }

    /** Everything the management service holds about members, roles and service accounts. */
    private Map<String, Object> snapshot() {
        return Map.of(
                "members", jdbc.queryForList("SELECT workspace_id, account, role_id FROM workspace_member "
                        + "ORDER BY workspace_id, account"),
                "roles", jdbc.queryForList("SELECT id, name FROM workspace_role ORDER BY id"),
                "serviceAccounts", jdbc.queryForList("SELECT id, name, role_id FROM service_account ORDER BY id"));
    }

    private static MockHttpServletRequestBuilder as(String session, MockHttpServletRequestBuilder request) {
        return session == null ? request : request.cookie(new Cookie("sessionToken", session));
    }
}
