package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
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
import com.opik.enterprise.workspace.pl.MemberRemoved;
import com.opik.enterprise.workspace.pl.MemberRoleChanged;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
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
 * US-MEM-03 through {@code PUT /enterprise-api/workspaces/{name}/members/{account}/role} ({@code changeMemberRole})
 * and {@code DELETE /enterprise-api/workspaces/{name}/members/{account}} ({@code removeMember}); the effect is checked
 * through the endpoints the changed person uses next (my-permissions, workspaces/mine, Opik's auth callback). Real
 * MySQL, fixtures.md data; only the employee directory is the stub.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
@RecordApplicationEvents
class ChangeAndRemoveWorkspaceMemberTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    ApplicationEvents events;

    AccessFixtures fixtures;

    String liNa;
    String wangLei;
    String liuYang;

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
        wangLei = fixtures.signIn("wang.lei", "王磊", "研发 · Agent 组");
        liuYang = fixtures.signIn("liu.yang", "刘洋", "产品部");
    }

    @Test
    void ac1ReadToAnnotateTakesEffectAtOnceAndThePromptsAreRefused() throws Exception {
        changeRole(liNa, RD, "liu.yang", "annotate")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account").value("liu.yang"))
                .andExpect(jsonPath("$.name").value("刘洋"))
                .andExpect(jsonPath("$.roleId").value("annotate"))
                .andExpect(jsonPath("$.roleName").value("Annotate"))
                .andExpect(jsonPath("$.joinedAt").value(org.hamcrest.Matchers.startsWith("2026-11-12T14:00")));

        myPermissions(liuYang, RD)
                .andExpect(jsonPath("$.role").value("Annotate"))
                .andExpect(jsonPath("$.permissions").value(containsInAnyOrder("project_data_view",
                        "trace_span_thread_annotate", "annotation_queue_view", "annotation_queue_annotate")));
        callback(liuYang, RD, "/v1/private/prompts", "prompt_view").andExpect(status().isForbidden());
        assertThat(events.stream(MemberRoleChanged.class)).singleElement().satisfies(changed -> {
            assertThat(changed.workspaceId()).isEqualTo(fixtures.workspaceId(RD));
            assertThat(changed.workspaceName()).isEqualTo(RD);
            assertThat(changed.account()).isEqualTo("liu.yang");
            assertThat(changed.previousRoleId()).isEqualTo("read");
            assertThat(changed.newRoleId()).isEqualTo("annotate");
            assertThat(changed.operatorAccount()).isEqualTo("li.na");
        });
    }

    @Test
    void ac2ReadToWriteLetsHimCreateProjectsAtOnce() throws Exception {
        callback(liuYang, RD, "/v1/private/projects", "project_create").andExpect(status().isForbidden());

        changeRole(liNa, RD, "liu.yang", "write").andExpect(status().isOk());

        myPermissions(liuYang, RD).andExpect(jsonPath("$.permissions").value(hasItem("project_create")));
        callback(liuYang, RD, "/v1/private/projects", "project_create")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user").value("liu.yang"));
    }

    @Test
    void ac3TheManagerCannotChangeHerOwnRoleThroughTheApi() throws Exception {
        fixtures.member(RD, "zhou.ting", "manage", "2026-11-20 09:00:00");
        Snapshot before = snapshot();

        changeRole(liNa, RD, "li.na", "write")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CANNOT_MODIFY_SELF"));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(MemberRoleChanged.class)).isEmpty();
        myPermissions(liNa, RD).andExpect(jsonPath("$.roleId").value("manage"));
    }

    @Test
    void ac7TheOnlyManagerDemotingHerselfIsRefusedAndSheStaysManager() throws Exception {
        Snapshot before = snapshot();

        changeRole(liNa, RD, "li.na", "write")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CANNOT_MODIFY_SELF"));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(MemberRoleChanged.class)).isEmpty();
        myPermissions(liNa, RD).andExpect(jsonPath("$.roleId").value("manage"));
    }

    @Test
    void ac7APlatformAdminEnteringTheWorkspaceMayDemoteTheLastManager() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");

        changeRole(zhangWei, RD, "li.na", "write").andExpect(status().isOk());

        myPermissions(liNa, RD).andExpect(jsonPath("$.roleId").value("write"));
        members(zhangWei, RD).andExpect(jsonPath("$[?(@.roleId == 'manage')]").isEmpty());
        assertThat(events.stream(MemberRoleChanged.class)).singleElement()
                .satisfies(changed -> assertThat(changed.operatorAccount()).isEqualTo("zhang.wei"));
    }

    @Test
    void changingToAnUnknownRoleOrTheRoleOfSomeoneWhoIsNotAMemberIsRefusedAndNothingChanges() throws Exception {
        Snapshot before = snapshot();

        changeRole(liNa, RD, "liu.yang", "owner")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UNKNOWN_ROLE"));
        changeRole(liNa, RD, "liu.yang", null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UNKNOWN_ROLE"));
        changeRole(liNa, RD, "gao.peng", "write")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(MemberRoleChanged.class)).isEmpty();
    }

    @Test
    void ac4ARemovedMemberLosesAccessOnHisNextRequestAndHasNoWorkspaceLeft() throws Exception {
        callback(liuYang, RD, "/v1/private/projects", "project_data_view").andExpect(status().isOk());

        remove(liNa, RD, "liu.yang").andExpect(status().isNoContent());

        members(liNa, RD).andExpect(jsonPath("$[*].account").value(org.hamcrest.Matchers.contains("li.na",
                "wang.lei")));
        callback(liuYang, RD, "/v1/private/projects", "project_data_view").andExpect(status().isForbidden());
        myPermissions(liuYang, RD).andExpect(status().isForbidden());
        mockMvc.perform(get("/enterprise-api/workspaces/mine").cookie(new Cookie("sessionToken", liuYang)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        assertThat(events.stream(MemberRemoved.class)).singleElement().satisfies(removed -> {
            assertThat(removed.workspaceId()).isEqualTo(fixtures.workspaceId(RD));
            assertThat(removed.workspaceName()).isEqualTo(RD);
            assertThat(removed.account()).isEqualTo("liu.yang");
            assertThat(removed.operatorAccount()).isEqualTo("li.na");
        });
    }

    @Test
    void ac5RemovingWangLeiOnlyEndsHisMembershipAndTheWorkspaceStaysReachable() throws Exception {
        Snapshot before = snapshot();

        remove(liNa, RD, "wang.lei").andExpect(status().isNoContent());

        Snapshot after = snapshot();
        assertThat(after.users()).isEqualTo(before.users());
        assertThat(after.workspaces()).isEqualTo(before.workspaces());
        assertThat(after.members()).hasSize(before.members().size() - 1)
                .noneMatch(row -> "wang.lei".equals(row.get("account")));
        // Projects live in Opik under the workspace; the people still in it keep reading them.
        callback(liNa, RD, "/v1/private/projects", "project_data_view")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workspaceName").value(RD));
    }

    @Test
    void ac6AndAc7TheManagerCannotRemoveHerselfThroughTheApi() throws Exception {
        Snapshot before = snapshot();

        remove(liNa, RD, "li.na")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CANNOT_MODIFY_SELF"));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(MemberRemoved.class)).isEmpty();
        myPermissions(liNa, RD).andExpect(jsonPath("$.roleId").value("manage"));
    }

    @Test
    void ac7APlatformAdminEnteringTheWorkspaceMayRemoveTheLastManager() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");

        remove(zhangWei, RD, "li.na").andExpect(status().isNoContent());

        myPermissions(liNa, RD).andExpect(status().isForbidden());
        members(zhangWei, RD).andExpect(jsonPath("$[?(@.roleId == 'manage')]").isEmpty());
        assertThat(events.stream(MemberRemoved.class)).singleElement()
                .satisfies(removed -> assertThat(removed.operatorAccount()).isEqualTo("zhang.wei"));
    }

    @Test
    void removingSomeoneWhoIsNotAMemberIsRefusedWith404AndNothingChanges() throws Exception {
        Snapshot before = snapshot();

        remove(liNa, RD, "gao.peng")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(MemberRemoved.class)).isEmpty();
    }

    @Test
    void ac8NonManagersOutsidersAndAnArchivedWorkspaceAreRefusedWith403AndLiuYangKeepsHisRole() throws Exception {
        String zhouTing = fixtures.signIn("zhou.ting", "周婷", "客服部");
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        Snapshot active = snapshot();

        changeRole(wangLei, RD, "liu.yang", "write").andExpect(status().isForbidden());
        remove(wangLei, RD, "liu.yang").andExpect(status().isForbidden());
        changeRole(liuYang, RD, "wang.lei", "read").andExpect(status().isForbidden());
        remove(liuYang, RD, "wang.lei").andExpect(status().isForbidden());
        changeRole(zhouTing, RD, "liu.yang", "write").andExpect(status().isForbidden());
        remove(zhouTing, RD, "liu.yang").andExpect(status().isForbidden());
        changeRole(liNa, "no-such-workspace", "liu.yang", "write").andExpect(status().isForbidden());
        remove(liNa, "no-such-workspace", "liu.yang").andExpect(status().isForbidden());
        assertThat(snapshot()).isEqualTo(active);

        fixtures.setStatus(RD, "ARCHIVED");
        Snapshot archived = snapshot();
        changeRole(liNa, RD, "liu.yang", "write").andExpect(status().isForbidden());
        remove(liNa, RD, "liu.yang").andExpect(status().isForbidden());
        changeRole(zhangWei, RD, "liu.yang", "write").andExpect(status().isForbidden());
        remove(zhangWei, RD, "liu.yang").andExpect(status().isForbidden());

        assertThat(snapshot()).isEqualTo(archived);
        assertThat(jdbc.queryForObject("SELECT role_id FROM workspace_member WHERE account = 'liu.yang'",
                String.class)).isEqualTo("read");
        assertThat(events.stream(MemberRoleChanged.class)).isEmpty();
        assertThat(events.stream(MemberRemoved.class)).isEmpty();
    }

    @Test
    void dodWithoutALiveSessionChangingOrRemovingIsRefusedWith401AndNothingChanges() throws Exception {
        String signedOut = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
        identity.signOut(signedOut);
        Snapshot before = snapshot();

        mockMvc.perform(put("/enterprise-api/workspaces/{name}/members/{account}/role", RD, "liu.yang")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"roleId\":\"write\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/enterprise-api/workspaces/{name}/members/{account}", RD, "liu.yang"))
                .andExpect(status().isUnauthorized());
        changeRole("not-a-session", RD, "liu.yang", "write").andExpect(status().isUnauthorized());
        remove("not-a-session", RD, "liu.yang").andExpect(status().isUnauthorized());
        changeRole(signedOut, RD, "liu.yang", "write").andExpect(status().isUnauthorized());
        remove(signedOut, RD, "liu.yang").andExpect(status().isUnauthorized());

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(MemberRoleChanged.class)).isEmpty();
        assertThat(events.stream(MemberRemoved.class)).isEmpty();
    }

    ResultActions changeRole(String sessionToken, String workspace, String account, String roleId)
            throws Exception {
        String body = "{\"roleId\":" + (roleId == null ? "null" : "\"" + roleId + "\"") + "}";
        return mockMvc.perform(put("/enterprise-api/workspaces/{name}/members/{account}/role", workspace, account)
                .contentType(MediaType.APPLICATION_JSON).content(body)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions remove(String sessionToken, String workspace, String account) throws Exception {
        return mockMvc.perform(delete("/enterprise-api/workspaces/{name}/members/{account}", workspace, account)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions members(String sessionToken, String workspace) throws Exception {
        return mockMvc.perform(get("/enterprise-api/workspaces/{name}/members", workspace)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions myPermissions(String sessionToken, String workspace) throws Exception {
        return mockMvc.perform(get("/enterprise-api/workspaces/{name}/my-permissions", workspace)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions callback(String sessionToken, String workspace, String path, String permission) throws Exception {
        return mockMvc.perform(post("/opik/auth-session")
                .cookie(new Cookie("sessionToken", sessionToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"workspaceName\":\"" + workspace + "\",\"path\":\"" + path + "\","
                        + "\"requiredPermissions\":[\"" + permission + "\"]}"));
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
