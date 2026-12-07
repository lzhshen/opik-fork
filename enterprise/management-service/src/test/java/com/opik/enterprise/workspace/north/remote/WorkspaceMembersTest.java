package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RISK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.south.adapter.StubEmployeeDirectoryAdapter;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * US-MEM-01 through {@code GET /enterprise-api/workspaces/{name}/members} ({@code listMembers}) and
 * {@code GET /enterprise-api/workspaces/{name}/permissions} ({@code getMyPermissions}): a workspace manager sees who
 * can reach the workspace's data and with which role. Real MySQL, fixtures.md data.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class WorkspaceMembersTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    StubEmployeeDirectoryAdapter stubDirectory;

    AccessFixtures fixtures;

    String liNa;
    String wangLei;
    String liuYang;

    @BeforeEach
    void seed() {
        // One Spring context shares the schema: start every case from fixtures.md as written.
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.workspace(RD, "ACTIVE", "2026-11-03 09:00:00");
        fixtures.workspace(CS, "ACTIVE", "2026-11-08 09:00:00");
        fixtures.workspace(RISK, "ACTIVE", "2026-11-20 09:00:00");
        fixtures.member(RD, "li.na", "manage", "2026-11-03 09:00:00");
        fixtures.member(RD, "wang.lei", "write", "2026-11-05 10:30:00");
        fixtures.member(RD, "liu.yang", "read", "2026-11-12 14:00:00");
        fixtures.member(CS, "zhou.ting", "manage", "2026-11-08 09:00:00");
        fixtures.member(CS, "li.na", "write", "2026-11-08 09:00:00");
        liNa = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
        wangLei = fixtures.signIn("wang.lei", "王磊", "研发 · Agent 组");
        liuYang = fixtures.signIn("liu.yang", "刘洋", "产品部");
    }

    @Test
    void ac1ManagerSeesEveryMemberWithRoleAccountDepartmentAndJoinDate() throws Exception {
        members(liNa, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].account").value("li.na"))
                .andExpect(jsonPath("$[0].name").value("李娜"))
                .andExpect(jsonPath("$[0].department").value("研发 · Agent 组"))
                .andExpect(jsonPath("$[0].roleId").value("manage"))
                .andExpect(jsonPath("$[0].roleName").value("Manage"))
                .andExpect(jsonPath("$[0].joinedAt").value("2026-11-03T09:00:00Z"))
                .andExpect(jsonPath("$[0].neverSignedIn").value(false))
                .andExpect(jsonPath("$[1].account").value("wang.lei"))
                .andExpect(jsonPath("$[1].name").value("王磊"))
                .andExpect(jsonPath("$[1].roleName").value("Write"))
                .andExpect(jsonPath("$[1].joinedAt").value("2026-11-05T10:30:00Z"))
                .andExpect(jsonPath("$[2].account").value("liu.yang"))
                .andExpect(jsonPath("$[2].name").value("刘洋"))
                .andExpect(jsonPath("$[2].department").value("产品部"))
                .andExpect(jsonPath("$[2].roleName").value("Read"))
                .andExpect(jsonPath("$[2].neverSignedIn").value(false));
    }

    @Test
    void ac1ManagerHoldsMemberManageInTheWorkspace() throws Exception {
        permissions(liNa, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roleId").value("manage"))
                .andExpect(jsonPath("$.permissions[?(@ == 'member_manage')]").exists());
    }

    @Test
    void ac2PlatformAdminIsNotListedYetMayViewTheListAsManage() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");

        members(liNa, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.account == 'zhang.wei')]").isEmpty());
        members(zhangWei, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[?(@.account == 'zhang.wei')]").isEmpty());
        permissions(zhangWei, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roleId").value("manage"))
                .andExpect(jsonPath("$.permissions[?(@ == 'member_manage')]").exists());
    }

    @Test
    void ac4MemberWhoNeverSignedInIsMarkedAndDescribedFromTheDirectory() throws Exception {
        fixtures.member(RD, "xu.li", "read", "2026-11-20 09:00:00");

        members(liNa, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[3].account").value("xu.li"))
                .andExpect(jsonPath("$[3].name").value("徐丽"))
                .andExpect(jsonPath("$[3].department").value("数据科学部"))
                .andExpect(jsonPath("$[3].neverSignedIn").value(true))
                .andExpect(jsonPath("$[0].neverSignedIn").value(false));
    }

    @Test
    void ac4WithTheDirectoryUnavailableSignedInMembersStillShowTheirNameAndDepartment() throws Exception {
        fixtures.member(RD, "xu.li", "read", "2026-11-20 09:00:00");
        stubDirectory.makeUnavailable(true);

        members(liNa, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[1].name").value("王磊"))
                .andExpect(jsonPath("$[1].department").value("研发 · Agent 组"))
                .andExpect(jsonPath("$[2].name").value("刘洋"))
                .andExpect(jsonPath("$[2].department").value("产品部"))
                .andExpect(jsonPath("$[3].account").value("xu.li"))
                .andExpect(jsonPath("$[3].neverSignedIn").value(true));
    }

    @Test
    void ac5NonManagersAndOutsidersAreRefusedWith403AndNothingChanges() throws Exception {
        String zhouTing = fixtures.signIn("zhou.ting", "周婷", "客服部");
        Snapshot before = snapshot();

        expectForbidden(members(wangLei, RD));
        expectForbidden(members(liuYang, RD));
        expectForbidden(members(zhouTing, RD));
        expectForbidden(members(liNa, "no-such-workspace"));

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void ac5AWriterDoesNotHoldMemberManage() throws Exception {
        permissions(wangLei, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roleId").value("write"))
                .andExpect(jsonPath("$.permissions[?(@ == 'member_manage')]").isEmpty())
                .andExpect(jsonPath("$.permissions[?(@ == 'project_create')]").exists());
        expectForbidden(permissions(fixtures.signIn("zhou.ting", "周婷", "客服部"), RD));
    }

    @Test
    void ac5WithoutALiveSessionTheListIsRefusedWith401AndNothingChanges() throws Exception {
        String signedOut = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
        identity.signOut(signedOut);
        Snapshot before = snapshot();

        expectUnauthenticated(mockMvc.perform(get("/enterprise-api/workspaces/{name}/members", RD)));
        expectUnauthenticated(members("not-a-session", RD));
        expectUnauthenticated(members(signedOut, RD));
        expectUnauthenticated(permissions(signedOut, RD));

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void ac5AnArchivedWorkspaceIsClosedEvenToItsManagerAndPlatformAdmins() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        fixtures.setStatus(RD, "ARCHIVED");
        Snapshot before = snapshot();

        expectForbidden(members(liNa, RD));
        expectForbidden(members(zhangWei, RD));
        expectForbidden(permissions(liNa, RD));

        assertThat(snapshot()).isEqualTo(before);
    }

    private void expectForbidden(ResultActions result) throws Exception {
        result.andExpect(status().isForbidden())
                .andExpect(content().string(not(containsString("li.na"))))
                .andExpect(content().string(not(containsString("member_manage"))));
    }

    private void expectUnauthenticated(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(content().string(""));
    }

    private Snapshot snapshot() {
        return new Snapshot(
                jdbc.queryForList("SELECT workspace_id, account, role_id, joined_at FROM workspace_member"
                        + " ORDER BY workspace_id, account"),
                jdbc.queryForList("SELECT account, display_name, department, platform_role, status FROM identity_user"
                        + " ORDER BY account"),
                jdbc.queryForObject("SELECT COUNT(*) FROM identity_session", Integer.class),
                jdbc.queryForList("SELECT name, status FROM workspace ORDER BY name"));
    }

    private record Snapshot(List<Map<String, Object>> members, List<Map<String, Object>> users, int sessions,
            List<Map<String, Object>> workspaces) {
    }

    @AfterEach
    void restoreDirectory() {
        stubDirectory.makeUnavailable(false);
    }

    ResultActions members(String sessionToken, String workspace) throws Exception {
        return mockMvc.perform(get("/enterprise-api/workspaces/{name}/members", workspace)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions permissions(String sessionToken, String workspace) throws Exception {
        return mockMvc.perform(get("/enterprise-api/workspaces/{name}/permissions", workspace)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }
}
