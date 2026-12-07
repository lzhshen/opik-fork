package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RISK;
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
 * US-AUTH-02 through {@code GET /enterprise-api/workspaces/mine} ({@code listMyWorkspaces}): the workspaces a signed-in
 * person can enter, oldest first, which is what the page decides the landing place from. Real MySQL, fixtures.md data.
 */
@SpringBootTest(properties = {
        "enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.built-in-admin.enabled=true",
        "enterprise.identity.built-in-admin.password=" + MyWorkspacesTest.ADMIN_PASSWORD})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class MyWorkspacesTest {

    static final String ADMIN_PASSWORD = "Adm1n-Pa55word";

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
        jdbc.update("DELETE FROM workspace_role WHERE id = 'evaluator'");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
    }

    @ParameterizedTest(name = "AC-1: {0} can enter [{1}]")
    @CsvSource(delimiter = '|', value = {
            "wang.lei  | rd-agent-platform",
            "li.na     | rd-agent-platform cs-chatbot",
            "liu.yang  | rd-agent-platform",
            "zhao.min  | ''"})
    void employeeSeesTheWorkspacesTheyBelongToOldestFirst(String account, String expected) throws Exception {
        assertThat(mine(fixtures.signIn(account))).isEqualTo(names(expected));
    }

    @Test
    void platformAdminSeesEveryActiveWorkspaceWithoutBeingAMember() throws Exception {
        assertThat(mine(fixtures.signIn("zhang.wei"))).containsExactly(RD, CS, RISK);
        assertThat(mine(builtInAdminSession())).containsExactly(RD, CS, RISK);
    }

    @ParameterizedTest(name = "US-NAV-03 AC-1/AC-2: {0} switches between [{1}]")
    @CsvSource(delimiter = '|', value = {
            "li.na     | rd-agent-platform=Manage cs-chatbot=Write",
            "wang.lei  | rd-agent-platform=Write",
            "liu.yang  | rd-agent-platform=Read",
            "chen.jing | cs-chatbot=Annotate",
            "zhao.min  | ''"})
    void switcherOffersEachJoinedWorkspaceWithTheRoleHeldThere(String account, String expected) throws Exception {
        assertThat(mineWithRoles(fixtures.signIn(account))).isEqualTo(names(expected));
    }

    @Test
    void switcherShowsACustomRoleByItsOwnName() throws Exception {
        jdbc.update("INSERT IGNORE INTO workspace_role (id, name, kind) VALUES ('evaluator', '评测员', 'CUSTOM')");
        fixtures.member(RISK, "lin.yue", "evaluator");

        assertThat(mineWithRoles(fixtures.signIn("lin.yue"))).containsExactly(RISK + "=评测员");
    }

    @Test
    void platformAdminCountsAsManageInEveryActiveWorkspace() throws Exception {
        assertThat(mineWithRoles(fixtures.signIn("zhang.wei")))
                .containsExactly(RD + "=Manage", CS + "=Manage", RISK + "=Manage");
        assertThat(mineWithRoles(builtInAdminSession()))
                .containsExactly(RD + "=Manage", CS + "=Manage", RISK + "=Manage");
    }

    @Test
    void usNav03Ac6RemovedWhileSignedInDisappearsFromTheVeryNextRequest() throws Exception {
        String session = fixtures.signIn("li.na");
        assertThat(mine(session)).containsExactly(RD, CS);

        fixtures.removeMember(CS, "li.na");

        assertThat(mineWithRoles(session)).containsExactly(RD + "=Manage");
    }

    @Test
    void ac3AddedToAWorkspaceShowsUpOnTheNextSignIn() throws Exception {
        assertThat(mine(fixtures.signIn("zhao.min"))).isEmpty();

        fixtures.member(RD, "zhao.min", "read");

        assertThat(mine(fixtures.signIn("zhao.min"))).containsExactly(RD);
    }

    @Test
    void ac5RemovedFromAWorkspaceDropsItOnTheNextSignIn() throws Exception {
        fixtures.removeMember(CS, "li.na");

        assertThat(mine(fixtures.signIn("li.na"))).containsExactly(RD);
    }

    @Test
    void archivedWorkspaceIsOfferedToNobodyNotEvenPlatformAdmins() throws Exception {
        fixtures.setStatus(CS, "ARCHIVED");

        assertThat(mine(fixtures.signIn("li.na"))).containsExactly(RD);
        assertThat(mine(fixtures.signIn("zhang.wei"))).containsExactly(RD, RISK);
        assertThat(mine(builtInAdminSession())).containsExactly(RD, RISK);
    }

    @Test
    void withoutALiveSessionTheListIsRefusedWith401AndNothingChanges() throws Exception {
        String signedOut = fixtures.signIn("li.na");
        identity.signOut(signedOut);
        int sessionsBefore = count("identity_session");
        int membersBefore = count("workspace_member");

        expectUnauthenticated(mockMvc.perform(get("/enterprise-api/workspaces/mine")));
        expectUnauthenticated(request("not-a-session"));
        expectUnauthenticated(request(signedOut));

        String expired = fixtures.signIn("wang.lei");
        jdbc.update("UPDATE identity_session SET expires_at = NOW(3) - INTERVAL 1 MINUTE WHERE account = 'wang.lei'");
        expectUnauthenticated(request(expired));

        assertThat(count("workspace_member")).isEqualTo(membersBefore);
        assertThat(count("identity_session")).isEqualTo(sessionsBefore + 1);
    }

    private void expectUnauthenticated(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$[0]").doesNotExist());
    }

    private ResultActions request(String sessionToken) throws Exception {
        return mockMvc.perform(get("/enterprise-api/workspaces/mine").cookie(new Cookie("sessionToken", sessionToken)));
    }

    private List<String> mine(String sessionToken) throws Exception {
        String body = request(sessionToken)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<String> names = new ArrayList<>();
        for (JsonNode workspace : json.readTree(body)) {
            names.add(workspace.get("name").asText());
        }
        return names;
    }

    private List<String> mineWithRoles(String sessionToken) throws Exception {
        String body = request(sessionToken)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<String> entries = new ArrayList<>();
        for (JsonNode workspace : json.readTree(body)) {
            entries.add(workspace.get("name").asText() + "=" + workspace.path("role").asText());
        }
        return entries;
    }

    private String builtInAdminSession() throws Exception {
        return mockMvc.perform(post("/enterprise-api/auth/local-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"" + ADMIN_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("sessionToken").getValue();
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private static List<String> names(String spaceSeparated) {
        return spaceSeparated.isBlank() ? List.of() : List.of(spaceSeparated.trim().split("\\s+"));
    }
}
