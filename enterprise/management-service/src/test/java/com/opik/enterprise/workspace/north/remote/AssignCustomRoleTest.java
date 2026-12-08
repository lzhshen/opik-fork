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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

    @ParameterizedTest(name = "AC-3: 林悦 as 评测员 asking Opik for {1} at {0} is {2}")
    @CsvSource({
            // 读取数据集
            "/v1/private/datasets,                                          dataset_view,               allowed",
            // 读取提示词
            "/v1/private/prompts,                                           prompt_view,                allowed",
            // 给 trace 加标注
            "/v1/private/traces/0190a1b2-0000-7000-8000-0000000000aa/feedback-scores, trace_span_thread_annotate, allowed",
            // 创建数据集
            "/v1/private/datasets,                                          dataset_create,             refused",
            // 读取仪表盘
            "/v1/private/dashboards,                                        dashboard_view,             refused"})
    void ac3OpikAllowsOrRefusesWhatEvaluatorGrantsAndARefusalChangesNothing(String path, String permission,
            String result) throws Exception {
        fixtures.removeMember(RISK, "lin.yue");
        fixtures.member(RISK, "lin.yue", evaluatorId);
        String linYue = fixtures.signIn("lin.yue");
        Map<String, Object> before = snapshot();

        ResultActions answer = callback(linYue, path, permission);
        if (result.equals("allowed")) {
            answer.andExpect(status().isOk())
                    .andExpect(jsonPath("$.user").value("lin.yue"))
                    .andExpect(jsonPath("$.workspaceName").value(RISK))
                    .andExpect(jsonPath("$.workspaceId").value(fixtures.workspaceId(RISK)));
        } else {
            answer.andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.user").doesNotExist())
                    .andExpect(jsonPath("$.workspaceId").doesNotExist());
            callback(sunHao, path, permission).andExpect(status().isOk())
                    .andExpect(jsonPath("$.user").value("sun.hao"));
        }
        callback(null, path, permission).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.user").doesNotExist());

        assertThat(snapshot()).isEqualTo(before);
    }

    @ParameterizedTest(name = "AC-5: a service account asking for \"{0}\" is refused and none is created")
    @CsvSource({"evaluator-id", "评测员"})
    void ac5AServiceAccountCannotHoldACustomRoleAndNoneIsCreated(String role) throws Exception {
        String asked = role.equals("evaluator-id") ? evaluatorId : role;
        Map<String, Object> before = snapshot();

        applyServiceAccount(sunHao, "risk-eval-ci", asked)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SERVICE_ACCOUNT_ROLE_NOT_ALLOWED"));

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void ac5ReadOrWriteIsAcceptedFromTheManagerButNotFromOthers() throws Exception {
        applyServiceAccount(sunHao, "risk-eval-read", "Read").andExpect(status().isCreated());
        applyServiceAccount(sunHao, "risk-eval-write", "Write").andExpect(status().isCreated());
        Map<String, Object> before = snapshot();

        applyServiceAccount(fixtures.signIn("lin.yue"), "risk-eval-other", "Read").andExpect(status().isForbidden());
        applyServiceAccount(null, "risk-eval-other", "Read").andExpect(status().isUnauthorized());

        assertThat(snapshot()).isEqualTo(before);
    }

    private ResultActions callback(String session, String path, String permission) throws Exception {
        String body = "{\"workspaceName\":\"" + RISK + "\",\"path\":\"" + path
                + "\",\"requiredPermissions\":[\"" + permission + "\"]}";
        return mockMvc.perform(as(session, post("/opik/auth-session"))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions applyServiceAccount(String session, String name, String role) throws Exception {
        String body = "{\"name\":\"" + name + "\",\"role\":\"" + role + "\",\"purpose\":\"风控评测流水线\"}";
        return mockMvc.perform(as(session, post("/enterprise-api/workspaces/{name}/service-accounts", RISK))
                .contentType(MediaType.APPLICATION_JSON).content(body));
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
