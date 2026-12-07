package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.south.adapter.StubEmployeeDirectoryAdapter;
import com.opik.enterprise.workspace.pl.MembersAdded;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import java.time.ZoneOffset;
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

/**
 * US-MEM-02 through {@code POST /enterprise-api/workspaces/{name}/members} ({@code addMembers}): a workspace manager
 * puts colleagues from the employee directory into the workspace with one shared role. Real MySQL, fixtures.md data;
 * only the employee directory is the stub.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
@RecordApplicationEvents
class AddWorkspaceMembersTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    StubEmployeeDirectoryAdapter stubDirectory;

    @Autowired
    ApplicationEvents events;

    AccessFixtures fixtures;

    String liNa;

    @BeforeEach
    void seed() {
        // One Spring context shares the schema: start every case from fixtures.md as written.
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        jdbc.update("DELETE FROM identity_session");
        jdbc.update("DELETE FROM identity_user");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.workspace(RD, "ACTIVE", "2026-11-03 09:00:00");
        fixtures.workspace(CS, "ACTIVE", "2026-11-08 09:00:00");
        fixtures.member(RD, "li.na", "manage", "2026-11-03 09:00:00");
        fixtures.member(RD, "wang.lei", "write", "2026-11-05 10:30:00");
        fixtures.member(RD, "liu.yang", "read", "2026-11-12 14:00:00");
        fixtures.member(CS, "zhou.ting", "manage", "2026-11-08 09:00:00");
        liNa = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
        fixtures.signIn("wang.lei", "王磊", "研发 · Agent 组");
        fixtures.signIn("liu.yang", "刘洋", "产品部");
    }

    @AfterEach
    void restoreDirectory() {
        stubDirectory.makeUnavailable(false);
    }

    @Test
    void ac1TheManagerAddsGaoPengAsWriteAndHeIsListedFromToday() throws Exception {
        String today = LocalDate.now(ZoneOffset.UTC).toString();

        add(liNa, RD, "write", "gao.peng")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].account").value("gao.peng"))
                .andExpect(jsonPath("$[0].roleId").value("write"))
                .andExpect(jsonPath("$[0].roleName").value("Write"));

        members(liNa, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[3].account").value("gao.peng"))
                .andExpect(jsonPath("$[3].name").value("高鹏"))
                .andExpect(jsonPath("$[3].roleName").value("Write"))
                .andExpect(jsonPath("$[3].joinedAt").value(org.hamcrest.Matchers.startsWith(today)));
        assertThat(events.stream(MembersAdded.class)).singleElement().satisfies(added -> {
            assertThat(added.workspaceName()).isEqualTo(RD);
            assertThat(added.accounts()).containsExactly("gao.peng");
            assertThat(added.roleId()).isEqualTo("write");
            assertThat(added.operatorAccount()).isEqualTo("li.na");
        });
    }

    @Test
    void ac2HeFangAndXuLiJoinTogetherAsAnnotate() throws Exception {
        add(liNa, RD, "annotate", "he.fang", "xu.li")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(2));

        members(liNa, RD)
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[?(@.account == 'he.fang')].roleName").value(org.hamcrest.Matchers.contains("Annotate")))
                .andExpect(jsonPath("$[?(@.account == 'xu.li')].roleName").value(org.hamcrest.Matchers.contains("Annotate")));
        assertThat(events.stream(MembersAdded.class)).singleElement()
                .satisfies(added -> assertThat(added.accounts()).containsExactly("he.fang", "xu.li"));
    }

    @org.junit.jupiter.params.ParameterizedTest(name = "AC-4: adding gao.peng together with {0} is refused with {1} {2}")
    @org.junit.jupiter.params.provider.CsvSource({
            "wang.lei,  409, ALREADY_A_MEMBER",
            "zhang.wei, 400, NOT_ADMISSIBLE",
            "ghost,     400, NOT_ADMISSIBLE"})
    void ac4AMemberAPlatformAdminOrSomeoneOutsideTheDirectoryRefusesTheWholeBatch(String account, int status,
            String code) throws Exception {
        Snapshot before = snapshot();

        add(liNa, RD, "write", "gao.peng", account)
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.code").value(code));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(MembersAdded.class)).isEmpty();
    }

    @org.junit.jupiter.params.ParameterizedTest(name = "AC-6: role {0} with accounts [{1}] is refused with {2}")
    @org.junit.jupiter.params.provider.CsvSource({
            "write,  '',       NO_ONE_TO_ADD",
            "owner,  gao.peng, UNKNOWN_ROLE",
            ",       gao.peng, UNKNOWN_ROLE"})
    void ac6NobodyPickedOrAnUnknownRoleIsRefusedWith400AndNothingChanges(String roleId, String account, String code)
            throws Exception {
        Snapshot before = snapshot();

        add(liNa, RD, roleId, account.isEmpty() ? new String[0] : new String[] {account})
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(code));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(MembersAdded.class)).isEmpty();
    }

    @Test
    void ac7WithTheDirectoryUnavailableAddingIsRefusedWith503YetExistingMembersStillShowTheirNames() throws Exception {
        stubDirectory.makeUnavailable(true);
        Snapshot before = snapshot();

        add(liNa, RD, "write", "gao.peng")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("DIRECTORY_UNAVAILABLE"));
        mockMvc.perform(get("/enterprise-api/directory/employees").param("q", "高鹏")
                        .cookie(new Cookie("sessionToken", liNa)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("DIRECTORY_UNAVAILABLE"));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(MembersAdded.class)).isEmpty();
        members(liNa, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name").value(org.hamcrest.Matchers.contains("李娜", "王磊", "刘洋")))
                .andExpect(jsonPath("$[1].department").value("研发 · Agent 组"));
    }

    @Test
    void ac5MaChaoWhoNeverSignedInIsAddedAsReadAndEntersTheWorkspaceOnFirstSignIn() throws Exception {
        add(liNa, RD, "read", "ma.chao")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].account").value("ma.chao"))
                .andExpect(jsonPath("$[0].name").value("马超"))
                .andExpect(jsonPath("$[0].neverSignedIn").value(true));

        String maChao = fixtures.signIn("ma.chao", "马超", "运营部");

        mockMvc.perform(get("/enterprise-api/workspaces/mine").cookie(new Cookie("sessionToken", maChao)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name").value(org.hamcrest.Matchers.contains(RD)))
                .andExpect(jsonPath("$[0].role").value("Read"));
        mockMvc.perform(get("/enterprise-api/workspaces/{name}/my-permissions", RD)
                        .cookie(new Cookie("sessionToken", maChao)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roleId").value("read"))
                .andExpect(jsonPath("$.role").value("Read"))
                .andExpect(jsonPath("$.permissions").value(org.hamcrest.Matchers.containsInAnyOrder(
                        "alert_view", "annotation_queue_view", "dashboard_view", "dataset_view", "experiment_view",
                        "generative_ui_view", "online_evaluation_rule_view", "optimization_run_view",
                        "project_data_view", "prompt_view")))
                .andExpect(jsonPath("$.permissions").value(
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem("member_manage"))));
        mockMvc.perform(post("/opik/auth-session")
                        .cookie(new Cookie("sessionToken", maChao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"workspaceName\":\"" + RD + "\",\"path\":\"/v1/private/projects\","
                                + "\"requiredPermissions\":[\"project_data_view\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user").value("ma.chao"))
                .andExpect(jsonPath("$.workspaceId").value(fixtures.workspaceId(RD)))
                .andExpect(jsonPath("$.workspaceName").value(RD));
    }

    @Test
    void dodAPlatformAdminEnteringTheWorkspaceMayAddMembersToo() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");

        add(zhangWei, RD, "read", "gao.peng").andExpect(status().isCreated());

        members(liNa, RD).andExpect(jsonPath("$[?(@.account == 'gao.peng')].roleId")
                .value(org.hamcrest.Matchers.contains("read")));
        assertThat(events.stream(MembersAdded.class)).singleElement()
                .satisfies(added -> assertThat(added.operatorAccount()).isEqualTo("zhang.wei"));
    }

    @Test
    void dodWithoutALiveSessionAddingIsRefusedWith401AndNothingChanges() throws Exception {
        String signedOut = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
        identity.signOut(signedOut);
        Snapshot before = snapshot();

        mockMvc.perform(post("/enterprise-api/workspaces/{name}/members", RD)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleId\":\"write\",\"accounts\":[\"gao.peng\"]}"))
                .andExpect(status().isUnauthorized());
        add("not-a-session", RD, "write", "gao.peng").andExpect(status().isUnauthorized());
        add(signedOut, RD, "write", "gao.peng").andExpect(status().isUnauthorized());

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(MembersAdded.class)).isEmpty();
    }

    @Test
    void dodNonManagersOutsidersAndAnArchivedWorkspaceAreRefusedWith403AndNothingChanges() throws Exception {
        String wangLei = fixtures.signIn("wang.lei", "王磊", "研发 · Agent 组");
        String liuYang = fixtures.signIn("liu.yang", "刘洋", "产品部");
        String zhouTing = fixtures.signIn("zhou.ting", "周婷", "客服部");
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        Snapshot active = snapshot();

        add(wangLei, RD, "write", "gao.peng").andExpect(status().isForbidden());
        add(liuYang, RD, "write", "gao.peng").andExpect(status().isForbidden());
        add(zhouTing, RD, "write", "gao.peng").andExpect(status().isForbidden());
        add(liNa, "no-such-workspace", "write", "gao.peng").andExpect(status().isForbidden());
        assertThat(snapshot()).isEqualTo(active);

        fixtures.setStatus(RD, "ARCHIVED");
        Snapshot archived = snapshot();
        add(liNa, RD, "write", "gao.peng").andExpect(status().isForbidden());
        add(zhangWei, RD, "write", "gao.peng").andExpect(status().isForbidden());

        assertThat(snapshot()).isEqualTo(archived);
        assertThat(events.stream(MembersAdded.class)).isEmpty();
    }

    ResultActions add(String sessionToken, String workspace, String roleId, String... accounts) throws Exception {
        String body = "{\"roleId\":" + (roleId == null ? "null" : "\"" + roleId + "\"") + ",\"accounts\":["
                + String.join(",", java.util.Arrays.stream(accounts).map(a -> "\"" + a + "\"").toList()) + "]}";
        return mockMvc.perform(post("/enterprise-api/workspaces/{name}/members", workspace)
                .contentType(MediaType.APPLICATION_JSON).content(body)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions members(String sessionToken, String workspace) throws Exception {
        return mockMvc.perform(get("/enterprise-api/workspaces/{name}/members", workspace)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    Snapshot snapshot() {
        return new Snapshot(
                jdbc.queryForList("SELECT workspace_id, account, role_id, joined_at FROM workspace_member"
                        + " ORDER BY workspace_id, account"),
                jdbc.queryForList("SELECT account, display_name, department, platform_role, status FROM identity_user"
                        + " ORDER BY account"),
                jdbc.queryForList("SELECT name, status FROM workspace ORDER BY name"));
    }

    record Snapshot(List<Map<String, Object>> members, List<Map<String, Object>> users,
            List<Map<String, Object>> workspaces) {
    }
}
