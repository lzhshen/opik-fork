package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RISK;
import static com.opik.enterprise.workspace.north.remote.WorkspacesTest.WORKSPACES;
import static com.opik.enterprise.workspace.north.remote.WorkspacesTest.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.pl.ManagerRevoked;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * US-WS-03 through {@code GET /enterprise-api/workspaces/{workspaceName}} ({@code getWorkspace}) and
 * {@code DELETE /enterprise-api/workspaces/{workspaceName}/managers/{account}} ({@code revokeManager}): a platform
 * admin looks into a workspace and takes Manage away from its managers. Real MySQL with fixtures.md data; people sign
 * in like a real login.
 */
@SpringBootTest(properties = "enterprise.identity.initial-platform-admins=zhang.wei")
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
@RecordApplicationEvents
class WorkspaceDetailTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    ApplicationEvents events;

    AccessFixtures fixtures;

    String zhangWei;

    @BeforeEach
    void seed() {
        // One Spring context shares the schema: start every case from fixtures.md as written.
        cleanServiceAccounts();
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.workspace(RD, "ACTIVE", "2026-11-03 09:00:00");
        fixtures.workspace(AccessFixtures.CS, "ACTIVE", "2026-11-08 09:00:00");
        fixtures.workspace(RISK, "ACTIVE", "2026-11-20 09:00:00");
        fixtures.member(RD, "li.na", "manage", "2026-11-03 09:00:00");
        fixtures.member(RD, "wang.lei", "write", "2026-11-05 10:30:00");
        fixtures.member(RD, "liu.yang", "read", "2026-11-12 14:00:00");
        fixtures.member(AccessFixtures.CS, "zhou.ting", "manage", "2026-11-08 09:00:00");
        fixtures.member(RISK, "sun.hao", "manage", "2026-11-20 09:00:00");
        fixtures.member(RISK, "lin.yue", "annotate", "2026-11-21 09:00:00");
        serviceAccount(RD, "support-agent-prod", "read", "ACTIVE", "2026-11-10 09:00:00");
        serviceAccount(RD, "ci-regression-eval", "write", "ACTIVE", "2026-11-15 09:00:00");
        serviceAccount(AccessFixtures.CS, "online-assistant-feedback", "write", "ACTIVE", "2026-11-18 09:00:00");
        serviceAccount(RD, "rag-search-prompts", "read", "PENDING_APPROVAL", "2026-12-01 09:00:00");
        enrol("li.na", "李娜", "研发 · Agent 组");
        enrol("wang.lei", "王磊", "研发 · Agent 组");
        enrol("liu.yang", "刘洋", "产品部");
        enrol("sun.hao", "孙浩", "风控部");
        enrol("lin.yue", "林悦", "风控部");
        zhangWei = enrol("zhang.wei", "张伟", "AI 平台部");
    }

    @AfterEach
    void cleanServiceAccounts() {
        // Other workspace tests share this schema and delete from workspace without knowing about service_account.
        jdbc.update("DELETE FROM service_account_api_key");
        jdbc.update("DELETE FROM service_account");
    }

    @Test
    void ac1TheDetailShowsCountsCreationManagersMembersAndEveryServiceAccount() throws Exception {
        detail(zhangWei, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(RD))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.createdAt").value("2026-11-03T09:00:00Z"))
                .andExpect(jsonPath("$.memberCount").value(3))
                .andExpect(jsonPath("$.serviceAccountCount").value(3))
                .andExpect(jsonPath("$.managers.length()").value(1))
                .andExpect(jsonPath("$.managers[0].account").value("li.na"))
                .andExpect(jsonPath("$.managers[0].name").value("李娜"))
                .andExpect(jsonPath("$.managers[0].department").value("研发 · Agent 组"))
                .andExpect(jsonPath("$.members[*].name").value(Matchers.contains("李娜", "王磊", "刘洋")))
                .andExpect(jsonPath("$.members[*].roleName").value(Matchers.contains("Manage", "Write", "Read")))
                .andExpect(jsonPath("$.members[1].account").value("wang.lei"))
                .andExpect(jsonPath("$.members[1].department").value("研发 · Agent 组"))
                .andExpect(jsonPath("$.members[1].joinedAt").value("2026-11-05T10:30:00Z"))
                .andExpect(jsonPath("$.members[2].joinedAt").value("2026-11-12T14:00:00Z"))
                .andExpect(jsonPath("$.serviceAccounts[*].name").value(Matchers.contains(
                        "support-agent-prod", "ci-regression-eval", "rag-search-prompts")))
                .andExpect(jsonPath("$.serviceAccounts[2].status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.serviceAccounts[0].requestedByName").value("李娜"));
    }

    @Test
    void ac1TheWorkspaceListCountsTheServiceAccountsLikeTheDetail() throws Exception {
        mockMvc.perform(as(zhangWei, get(WORKSPACES)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value(RD))
                .andExpect(jsonPath("$[0].serviceAccountCount").value(3))
                .andExpect(jsonPath("$[1].serviceAccountCount").value(1))
                .andExpect(jsonPath("$[2].serviceAccountCount").value(0));
    }

    @Test
    void anArchivedWorkspaceCanStillBeLookedInto() throws Exception {
        fixtures.setStatus(RD, "ARCHIVED");

        detail(zhangWei, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.memberCount").value(3));
    }

    @Test
    void thereIsNoDetailOfAWorkspaceThatDoesNotExist() throws Exception {
        detail(zhangWei, "no-such-team")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("WORKSPACE_NOT_FOUND"));
    }

    @Test
    void ac2RevokingWangLeiLeavesLiNaTheOnlyManagerAndWangLeiWriteKeepingWhenHeJoined() throws Exception {
        jdbc.update("UPDATE workspace_member SET role_id = 'manage' WHERE account = 'wang.lei'");
        Object joinedBefore = joinedAt(RD, "wang.lei");

        revoke(zhangWei, RD, "wang.lei")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.managers[*].name").value(Matchers.contains("李娜")))
                .andExpect(jsonPath("$.members[1].name").value("王磊"))
                .andExpect(jsonPath("$.members[1].roleId").value("write"))
                .andExpect(jsonPath("$.members[1].roleName").value("Write"))
                .andExpect(jsonPath("$.memberCount").value(3));

        assertThat(roleOf(RD, "wang.lei")).isEqualTo("write");
        assertThat(joinedAt(RD, "wang.lei")).isEqualTo(joinedBefore);
        detail(zhangWei, RD).andExpect(jsonPath("$.managers[*].account").value(Matchers.contains("li.na")));
        assertThat(events.stream(ManagerRevoked.class)).singleElement().satisfies(revoked -> {
            assertThat(revoked.workspaceId()).isEqualTo(fixtures.workspaceId(RD));
            assertThat(revoked.workspaceName()).isEqualTo(RD);
            assertThat(revoked.managerAccount()).isEqualTo("wang.lei");
            assertThat(revoked.operatorAccount()).isEqualTo("zhang.wei");
            assertThat(revoked.occurredAt()).isNotNull();
        });
    }

    @ParameterizedTest(name = "revoking {1} in {0} is refused with {2} {3} and nothing changes")
    @CsvSource({
            "rd-agent-platform, wang.lei, 409, NOT_A_MANAGER",
            "rd-agent-platform, gao.peng, 409, NOT_A_MANAGER",
            "no-such-team,      li.na,    404, WORKSPACE_NOT_FOUND"})
    void revokingSomeoneWhoIsNotAManagerIsRefusedAndNothingChanges(String workspace, String account, int status,
            String code) throws Exception {
        List<Map<String, Object>> before = memberRows();

        revoke(zhangWei, workspace, account)
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.code").value(code));

        assertThat(memberRows()).isEqualTo(before);
        assertThat(events.stream(ManagerRevoked.class)).isEmpty();
    }

    @Test
    void noManagerCanBeRevokedInAnArchivedWorkspace() throws Exception {
        fixtures.setStatus(RD, "ARCHIVED");
        List<Map<String, Object>> before = memberRows();

        revoke(zhangWei, RD, "li.na")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WORKSPACE_ARCHIVED"));

        assertThat(memberRows()).isEqualTo(before);
        assertThat(events.stream(ManagerRevoked.class)).isEmpty();
    }

    ResultActions revoke(String session, String workspace, String account) throws Exception {
        return mockMvc.perform(as(session, delete(WORKSPACES + "/" + workspace + "/managers/" + account)));
    }

    String roleOf(String workspace, String account) {
        List<String> roles = jdbc.queryForList("SELECT m.role_id FROM workspace_member m JOIN workspace w"
                + " ON w.id = m.workspace_id WHERE w.name = ? AND m.account = ?", String.class, workspace, account);
        return roles.isEmpty() ? null : roles.get(0);
    }

    Object joinedAt(String workspace, String account) {
        return jdbc.queryForObject("SELECT m.joined_at FROM workspace_member m JOIN workspace w"
                + " ON w.id = m.workspace_id WHERE w.name = ? AND m.account = ?", Object.class, workspace, account);
    }

    List<Map<String, Object>> memberRows() {
        return jdbc.queryForList("SELECT workspace_id, account, role_id, joined_at FROM workspace_member"
                + " ORDER BY workspace_id, account");
    }

    @Test
    void ac3WangLeiLosesTheManagementPermissionsAndTheMemberListOnHisNextRequest() throws Exception {
        jdbc.update("UPDATE workspace_member SET role_id = 'manage' WHERE account = 'wang.lei'");
        String wangLei = fixtures.signIn("wang.lei");
        mockMvc.perform(as(wangLei, get(WORKSPACES + "/" + RD + "/members"))).andExpect(status().isOk());

        revoke(zhangWei, RD, "wang.lei").andExpect(status().isOk());

        mockMvc.perform(as(wangLei, get(WORKSPACES + "/" + RD + "/permissions")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roleId").value("write"))
                .andExpect(jsonPath("$.permissions[*]").value(Matchers.not(Matchers.hasItem(
                        "workspace_settings_configure"))))
                .andExpect(jsonPath("$.permissions[*]").value(Matchers.not(Matchers.hasItem("member_manage"))));
        mockMvc.perform(as(wangLei, get(WORKSPACES + "/" + RD + "/members"))).andExpect(status().isForbidden());
    }

    @Test
    void ac4RevokingTheLastManagerLeavesTheWorkspaceWithoutAManagerInTheDetailAndTheList() throws Exception {
        revoke(zhangWei, RISK, "sun.hao")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.managers").isEmpty())
                .andExpect(jsonPath("$.members[0].roleId").value("write"));

        assertThat(roleOf(RISK, "sun.hao")).isEqualTo("write");
        detail(zhangWei, RISK).andExpect(jsonPath("$.managers").isEmpty());
        mockMvc.perform(as(zhangWei, get(WORKSPACES)))
                .andExpect(jsonPath("$[2].name").value(RISK))
                .andExpect(jsonPath("$[2].managers").isEmpty());
        assertThat(events.stream(ManagerRevoked.class)).singleElement()
                .satisfies(revoked -> assertThat(revoked.managerAccount()).isEqualTo("sun.hao"));
    }

    @Test
    void ac5LinYueAppointedFromTheDetailShowsAmongItsManagers() throws Exception {
        mockMvc.perform(as(zhangWei, AssignManagerTest.assign(RISK, "lin.yue"))).andExpect(status().isOk());

        detail(zhangWei, RISK)
                .andExpect(jsonPath("$.managers[*].name").value(Matchers.contains("孙浩", "林悦")))
                .andExpect(jsonPath("$.members[1].roleName").value("Manage"));
        mockMvc.perform(as(zhangWei, get(WORKSPACES)))
                .andExpect(jsonPath("$[2].managers[*].name").value(Matchers.contains("孙浩", "林悦")));
    }

    @Test
    void withoutASessionTheDetailAndRevokingAreRefusedWith401AndNothingChanges() throws Exception {
        List<Map<String, Object>> before = memberRows();

        mockMvc.perform(get(WORKSPACES + "/" + RD)).andExpect(status().isUnauthorized());
        mockMvc.perform(delete(WORKSPACES + "/" + RD + "/managers/li.na")).andExpect(status().isUnauthorized());
        detail("not-a-session", RD).andExpect(status().isUnauthorized());
        revoke("not-a-session", RD, "li.na").andExpect(status().isUnauthorized());

        assertThat(memberRows()).isEqualTo(before);
        assertThat(events.stream(ManagerRevoked.class)).isEmpty();
    }

    @ParameterizedTest(name = "{0}, who is not a platform admin, is refused with 403 and nothing changes")
    @ValueSource(strings = {"li.na", "wang.lei"})
    void someoneWhoIsNotAPlatformAdminIsRefusedWith403AndNothingChanges(String account) throws Exception {
        jdbc.update("UPDATE workspace_member SET role_id = 'manage' WHERE account = 'wang.lei'");
        String session = fixtures.signIn(account);
        List<Map<String, Object>> before = memberRows();

        detail(session, RD).andExpect(status().isForbidden());
        revoke(session, RD, "li.na").andExpect(status().isForbidden());
        revoke(session, RD, "wang.lei").andExpect(status().isForbidden());

        assertThat(memberRows()).isEqualTo(before);
        assertThat(events.stream(ManagerRevoked.class)).isEmpty();
    }

    ResultActions detail(String session, String workspace) throws Exception {
        return mockMvc.perform(as(session, get(WORKSPACES + "/" + workspace)));
    }

    /**
     * Signs the person in with the name and department fixtures.md gives them; someone already enrolled by another
     * test keeps whatever name they were enrolled with, so it is set again.
     */
    private String enrol(String account, String name, String department) {
        String session = fixtures.signIn(account, name, department);
        jdbc.update("UPDATE identity_user SET display_name = ?, department = ? WHERE account = ?", name, department,
                account);
        return session;
    }

    private void serviceAccount(String workspace, String name, String roleId, String status, String createdAt) {
        jdbc.update("INSERT INTO service_account (id, workspace_id, name, role_id, purpose, status, requested_by,"
                + " created_at) SELECT ?, id, ?, ?, ?, ?, ?, ? FROM workspace WHERE name = ?",
                UUID.randomUUID().toString(), name, roleId, "fixtures.md", status,
                workspace.equals(RD) ? "li.na" : "zhou.ting", createdAt, workspace);
    }
}
