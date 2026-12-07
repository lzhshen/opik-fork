package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.WorkspacesTest.WORKSPACES;
import static com.opik.enterprise.workspace.north.remote.WorkspacesTest.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.pl.ManagerAssigned;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-WS-02 through {@code POST /enterprise-api/workspaces/{workspaceName}/managers} ({@code assignManager}): a
 * platform admin appoints a manager. Real MySQL with fixtures.md data plus rd-search-team, created for the acceptance
 * without a manager; people sign in like a real login.
 */
@SpringBootTest(properties = "enterprise.identity.initial-platform-admins=zhang.wei")
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
@RecordApplicationEvents
class AssignManagerTest {

    static final String SEARCH = "rd-search-team";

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
        // One Spring context shares the schema: start every case from fixtures.md as written.
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
        fixtures.workspace(SEARCH, "ACTIVE", "2026-12-07 08:00:00");
    }

    @Test
    void ac1SomeoneWhoIsNotAMemberJoinsTheWorkspaceWithoutAManagerAsItsManager() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei");

        mockMvc.perform(as(zhangWei, assign(SEARCH, "gao.peng")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(SEARCH))
                .andExpect(jsonPath("$.managers.length()").value(1))
                .andExpect(jsonPath("$.managers[0].account").value("gao.peng"))
                .andExpect(jsonPath("$.managers[0].name").value("高鹏"))
                .andExpect(jsonPath("$.memberCount").value(1));

        assertThat(roleOf(SEARCH, "gao.peng")).isEqualTo("manage");
        mockMvc.perform(as(zhangWei, get(WORKSPACES)))
                .andExpect(jsonPath("$[3].name").value(SEARCH))
                .andExpect(jsonPath("$[3].managers[*].name").value(org.hamcrest.Matchers.contains("高鹏")));
        assertThat(events.stream(ManagerAssigned.class)).singleElement().satisfies(assigned -> {
            assertThat(assigned.workspaceId()).isEqualTo(fixtures.workspaceId(SEARCH));
            assertThat(assigned.workspaceName()).isEqualTo(SEARCH);
            assertThat(assigned.managerAccount()).isEqualTo("gao.peng");
            assertThat(assigned.previousRoleId()).isNull();
            assertThat(assigned.operatorAccount()).isEqualTo("zhang.wei");
            assertThat(assigned.occurredAt()).isNotNull();
        });
    }

    @Test
    void ac2AMemberWithAnotherRoleIsChangedToManageKeepingWhenHeJoined() throws Exception {
        Object joinedBefore = joinedAt(AccessFixtures.RD, "wang.lei");
        String zhangWei = fixtures.signIn("zhang.wei");

        mockMvc.perform(as(zhangWei, assign(AccessFixtures.RD, "wang.lei")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.managers[*].name").value(org.hamcrest.Matchers.contains("李娜", "王磊")))
                .andExpect(jsonPath("$.memberCount").value(3));

        assertThat(roleOf(AccessFixtures.RD, "wang.lei")).isEqualTo("manage");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM workspace_member m JOIN workspace w ON w.id ="
                + " m.workspace_id WHERE w.name = ?", Integer.class, AccessFixtures.RD)).isEqualTo(3);
        assertThat(joinedAt(AccessFixtures.RD, "wang.lei")).isEqualTo(joinedBefore);
        mockMvc.perform(as(zhangWei, get(WORKSPACES)))
                .andExpect(jsonPath("$[0].name").value(AccessFixtures.RD))
                .andExpect(jsonPath("$[0].managers[*].name").value(org.hamcrest.Matchers.contains("李娜", "王磊")));
        assertThat(events.stream(ManagerAssigned.class)).singleElement().satisfies(assigned -> {
            assertThat(assigned.managerAccount()).isEqualTo("wang.lei");
            assertThat(assigned.previousRoleId()).isEqualTo("write");
        });
    }

    @Test
    void ac3TheNewManagerHasTheManagementPermissionsOnHisNextRequestWithoutSigningInAgain() throws Exception {
        String wangLei = fixtures.signIn("wang.lei");
        mockMvc.perform(as(wangLei, get(WORKSPACES + "/" + AccessFixtures.RD + "/my-permissions")))
                .andExpect(jsonPath("$.role").value("Write"));
        mockMvc.perform(as(wangLei, configureSettings(AccessFixtures.RD))).andExpect(status().isForbidden());

        mockMvc.perform(as(fixtures.signIn("zhang.wei"), assign(AccessFixtures.RD, "wang.lei")))
                .andExpect(status().isOk());

        mockMvc.perform(as(wangLei, get(WORKSPACES + "/" + AccessFixtures.RD + "/my-permissions")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("Manage"))
                .andExpect(jsonPath("$.permissions.length()").value(41))
                .andExpect(jsonPath("$.permissions[*]").value(org.hamcrest.Matchers.hasItems(
                        "workspace_settings_configure", "member_manage")));
        mockMvc.perform(as(wangLei, configureSettings(AccessFixtures.RD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user").value("wang.lei"));
    }

    @Test
    void withoutASessionAppointingIsRefusedWith401AndNothingChanges() throws Exception {
        List<Map<String, Object>> before = memberRows();

        mockMvc.perform(assign(SEARCH, "gao.peng")).andExpect(status().isUnauthorized());
        mockMvc.perform(as("not-a-session", assign(SEARCH, "gao.peng"))).andExpect(status().isUnauthorized());

        assertThat(memberRows()).isEqualTo(before);
        assertThat(events.stream(ManagerAssigned.class)).isEmpty();
    }

    @ParameterizedTest(name = "{0}, who is not a platform admin, is refused with 403 and nothing changes")
    @ValueSource(strings = {"li.na", "wang.lei"})
    void someoneWhoIsNotAPlatformAdminIsRefusedWith403AndNothingChanges(String account) throws Exception {
        String session = fixtures.signIn(account);
        List<Map<String, Object>> before = memberRows();

        mockMvc.perform(as(session, assign(AccessFixtures.RD, "wang.lei"))).andExpect(status().isForbidden());
        mockMvc.perform(as(session, assign(SEARCH, "gao.peng"))).andExpect(status().isForbidden());

        assertThat(memberRows()).isEqualTo(before);
        assertThat(events.stream(ManagerAssigned.class)).isEmpty();
    }

    @ParameterizedTest(name = "AC-4: searching \"{0}\" for a manager leaves out platform admins")
    @ValueSource(strings = {"张伟", "zhang.wei"})
    void ac4TheManagerSearchLeavesOutPlatformAdmins(String keyword) throws Exception {
        mockMvc.perform(as(fixtures.signIn("zhang.wei"), get("/enterprise-api/directory/employees")
                        .param("q", keyword).param("excludePlatformAdmins", "true")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @ParameterizedTest(name = "AC-4: appointing {1} in {0} is refused with {2} {3} and nothing changes")
    @CsvSource({
            "rd-agent-platform, zhang.wei,   400, MANAGER_NOT_ADMISSIBLE",
            "rd-agent-platform, nobody.here, 400, MANAGER_NOT_ADMISSIBLE",
            "rd-agent-platform, li.na,       409, ALREADY_MANAGER",
            "no-such-team,      gao.peng,    404, WORKSPACE_NOT_FOUND",
            "rd-agent-platform, ,            400, ACCOUNT_REQUIRED"})
    void ac4SomeoneWhoCannotBeAppointedIsRefusedAndNothingChanges(String workspace, String account, int status,
            String code) throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei");
        List<Map<String, Object>> before = memberRows();

        mockMvc.perform(as(zhangWei, assign(workspace, account)))
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.code").value(code));

        assertThat(memberRows()).isEqualTo(before);
        assertThat(events.stream(ManagerAssigned.class)).isEmpty();
    }

    @Test
    void noManagerCanBeAppointedInAnArchivedWorkspace() throws Exception {
        fixtures.setStatus(AccessFixtures.RD, "ARCHIVED");
        List<Map<String, Object>> before = memberRows();

        mockMvc.perform(as(fixtures.signIn("zhang.wei"), assign(AccessFixtures.RD, "wang.lei")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WORKSPACE_ARCHIVED"));

        assertThat(memberRows()).isEqualTo(before);
        assertThat(events.stream(ManagerAssigned.class)).isEmpty();
    }

    /** {@code POST /enterprise-api/workspaces/{workspaceName}/managers} with {@code {"account": ...}}. */
    static MockHttpServletRequestBuilder assign(String workspace, String account) {
        return post(WORKSPACES + "/" + workspace + "/managers").contentType(MediaType.APPLICATION_JSON)
                .content(account == null ? "{}" : "{\"account\":\"" + account + "\"}");
    }

    /** Opik asking whether the person may change the workspace's settings ({@code POST /opik/auth-session}). */
    static MockHttpServletRequestBuilder configureSettings(String workspace) {
        return post("/opik/auth-session").contentType(MediaType.APPLICATION_JSON)
                .content("{\"workspaceName\":\"" + workspace + "\",\"path\":\"/v1/private/retention/rules\","
                        + "\"requiredPermissions\":[\"workspace_settings_configure\"]}");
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
}
