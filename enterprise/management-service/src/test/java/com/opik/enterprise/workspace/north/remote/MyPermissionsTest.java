package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * US-NAV-01 through {@code GET /enterprise-api/workspaces/{workspaceName}/my-permissions} ({@code getMyPermissions}):
 * the role and permission names the page builds the left menu and the role badge from. Real MySQL, fixtures.md data.
 */
@SpringBootTest(properties = {
        "enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.built-in-admin.enabled=true",
        "enterprise.identity.built-in-admin.password=" + MyPermissionsTest.ADMIN_PASSWORD})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class MyPermissionsTest {

    static final String ADMIN_PASSWORD = "Adm1n-Pa55word";

    /** rules.md §1: what Read holds, every "_view" name in use. */
    private static final List<String> READ = List.of("alert_view", "annotation_queue_view", "dashboard_view",
            "dataset_view", "experiment_view", "generative_ui_view", "online_evaluation_rule_view",
            "optimization_run_view", "project_data_view", "prompt_view");

    /** rules.md §1: what Annotate holds. */
    private static final List<String> ANNOTATE = List.of("annotation_queue_annotate", "annotation_queue_view",
            "project_data_view", "trace_span_thread_annotate");

    /** rules.md §1: the "workspace management" names only Manage holds. */
    private static final List<String> MANAGEMENT_ONLY = List.of("ai_provider_update", "member_manage",
            "service_account_manage", "workspace_settings_configure");

    private static final Map<String, Integer> SIZE = Map.of("Manage", 41, "Write", 37, "Read", 10, "Annotate", 4);

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    ObjectMapper json;

    AccessFixtures fixtures;

    @BeforeEach
    void seed() {
        // One Spring context shares the schema: start every case from fixtures.md as written.
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
    }

    @ParameterizedTest(name = "AC-1/AC-4: {0} in {1} is {2}")
    @CsvSource({
            "li.na,     rd-agent-platform, Manage",
            "wang.lei,  rd-agent-platform, Write",
            "liu.yang,  rd-agent-platform, Read",
            "chen.jing, cs-chatbot,        Annotate",
            "li.na,     cs-chatbot,        Write"})
    void memberGetsTheirRoleInThatWorkspaceAndWhatItGrants(String account, String workspace, String role)
            throws Exception {
        JsonNode answer = myPermissions(fixtures.signIn(account), workspace);

        assertThat(answer.get("role").asText()).isEqualTo(role);
        List<String> granted = names(answer.get("permissions"));
        assertThat(granted).hasSize(SIZE.get(role)).doesNotHaveDuplicates();
        switch (role) {
            case "Manage" -> assertThat(granted).containsAll(MANAGEMENT_ONLY).containsAll(READ);
            case "Write" -> assertThat(granted).containsAll(READ).doesNotContainAnyElementsOf(MANAGEMENT_ONLY)
                    .contains("playground_use", "trace_span_thread_annotate");
            case "Read" -> assertThat(granted).containsExactlyInAnyOrderElementsOf(READ);
            case "Annotate" -> assertThat(granted).containsExactlyInAnyOrderElementsOf(ANNOTATE);
            default -> throw new IllegalArgumentException(role);
        }
    }

    @Test
    void platformAdminCountsAsManageInAnyActiveWorkspaceWithoutBeingAMember() throws Exception {
        for (String session : List.of(fixtures.signIn("zhang.wei"), builtInAdminSession())) {
            JsonNode answer = myPermissions(session, CS);

            assertThat(answer.get("role").asText()).isEqualTo("Manage");
            assertThat(names(answer.get("permissions"))).hasSize(41).containsAll(MANAGEMENT_ONLY);
        }
    }

    @Test
    void withoutALiveSessionTheAnswerIs401AndNothingChanges() throws Exception {
        String signedOut = fixtures.signIn("li.na");
        identity.signOut(signedOut);
        String expired = fixtures.signIn("wang.lei");
        jdbc.update("UPDATE identity_session SET expires_at = NOW(3) - INTERVAL 1 MINUTE WHERE account = 'wang.lei'");
        Map<String, Integer> before = rowCounts();

        refused(mockMvc.perform(get(path(RD))), 401);
        refused(request("not-a-session", RD), 401);
        refused(request(signedOut, RD), 401);
        refused(request(expired, RD), 401);

        assertThat(rowCounts()).isEqualTo(before);
    }

    @Test
    void outsideTheWorkspaceTheAnswerIs403AndNothingChanges() throws Exception {
        String liuYang = fixtures.signIn("liu.yang");
        String chenJing = fixtures.signIn("chen.jing");
        Map<String, Integer> before = rowCounts();

        refused(request(liuYang, CS), 403);
        refused(request(chenJing, RD), 403);
        refused(request(liuYang, "no-such-workspace"), 403);

        assertThat(rowCounts()).isEqualTo(before);
    }

    @Test
    void archivedWorkspaceIsClosedToMembersAndPlatformAdminsAlikeAndNothingChanges() throws Exception {
        fixtures.setStatus(CS, "ARCHIVED");
        String chenJing = fixtures.signIn("chen.jing");
        String zhangWei = fixtures.signIn("zhang.wei");
        String admin = builtInAdminSession();
        Map<String, Integer> before = rowCounts();

        refused(request(chenJing, CS), 403);
        refused(request(zhangWei, CS), 403);
        refused(request(admin, CS), 403);

        assertThat(rowCounts()).isEqualTo(before);
    }

    private void refused(ResultActions result, int status) throws Exception {
        result.andExpect(status().is(status))
                .andExpect(jsonPath("$.role").doesNotExist())
                .andExpect(jsonPath("$.permissions").doesNotExist());
    }

    private static String path(String workspace) {
        return "/enterprise-api/workspaces/" + workspace + "/my-permissions";
    }

    private ResultActions request(String sessionToken, String workspace) throws Exception {
        return mockMvc.perform(get(path(workspace)).cookie(new Cookie("sessionToken", sessionToken)));
    }

    private JsonNode myPermissions(String sessionToken, String workspace) throws Exception {
        String body = request(sessionToken, workspace)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    private String builtInAdminSession() throws Exception {
        return mockMvc.perform(post("/enterprise-api/auth/local-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"" + ADMIN_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("sessionToken").getValue();
    }

    private Map<String, Integer> rowCounts() {
        return Map.of(
                "workspace", count("workspace"),
                "workspace_member", count("workspace_member"),
                "identity_session", count("identity_session"));
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private static List<String> names(JsonNode array) {
        List<String> names = new ArrayList<>();
        array.forEach(node -> names.add(node.asText()));
        return names;
    }
}
