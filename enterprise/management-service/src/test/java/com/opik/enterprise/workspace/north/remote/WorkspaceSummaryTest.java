package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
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
 * US-OVW-01 through {@code GET /enterprise-api/workspaces/{name}/summary} ({@code getWorkspaceSummary}): the numbers
 * and managers a member sees on the workspace overview. Real MySQL, fixtures.md data.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class WorkspaceSummaryTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    StubEmployeeDirectoryAdapter stubDirectory;

    AccessFixtures fixtures;

    String liuYang;

    @BeforeEach
    void seed() {
        // One Spring context shares the schema: start every case from fixtures.md as written.
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.workspace(RD, "ACTIVE", "2026-11-03 09:00:00");
        fixtures.workspace(CS, "ACTIVE", "2026-11-08 09:00:00");
        fixtures.member(RD, "li.na", "manage", "2026-11-03 09:00:00");
        fixtures.member(RD, "wang.lei", "write", "2026-11-05 10:30:00");
        fixtures.member(RD, "liu.yang", "read", "2026-11-12 14:00:00");
        fixtures.member(CS, "zhou.ting", "manage", "2026-11-08 09:00:00");
        fixtures.member(CS, "chen.jing", "annotate", "2026-11-08 09:00:00");
        fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
        liuYang = fixtures.signIn("liu.yang", "刘洋", "产品部");
    }

    @AfterEach
    void restoreDirectory() {
        stubDirectory.makeUnavailable(false);
    }

    @Test
    void ac1AMemberSeesTheMemberCountAndCreationDate() throws Exception {
        summary(liuYang, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(RD))
                .andExpect(jsonPath("$.memberCount").value(3))
                .andExpect(jsonPath("$.createdAt").value("2026-11-03T09:00:00Z"));
    }

    @Test
    void ac5AMemberSeesWhichManagersToContactWithNameAndDepartment() throws Exception {
        summary(liuYang, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.managers.length()").value(1))
                .andExpect(jsonPath("$.managers[0].account").value("li.na"))
                .andExpect(jsonPath("$.managers[0].name").value("李娜"))
                .andExpect(jsonPath("$.managers[0].department").value("研发 · Agent 组"));
    }

    @Test
    void ac6AWorkspaceWithoutManagersHasAnEmptyManagerList() throws Exception {
        fixtures.removeMember(RD, "li.na");

        summary(liuYang, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCount").value(2))
                .andExpect(jsonPath("$.managers").isArray())
                .andExpect(jsonPath("$.managers").isEmpty());
    }

    @Test
    void anyRoleMayOpenTheOverviewAndPlatformAdminsMayTooWithoutBeingCounted() throws Exception {
        String wangLei = fixtures.signIn("wang.lei", "王磊", "研发 · Agent 组");
        String chenJing = fixtures.signIn("chen.jing", "陈静", "客服部");
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");

        summary(wangLei, RD).andExpect(status().isOk()).andExpect(jsonPath("$.memberCount").value(3));
        summary(chenJing, CS).andExpect(status().isOk()).andExpect(jsonPath("$.memberCount").value(2));
        summary(zhangWei, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCount").value(3))
                .andExpect(jsonPath("$.managers[0].account").value("li.na"));
    }

    @Test
    void outsidersMissingAndArchivedWorkspacesAreRefusedWith403AndNothingChanges() throws Exception {
        String chenJing = fixtures.signIn("chen.jing", "陈静", "客服部");
        String zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        Snapshot before = snapshot();

        expectForbidden(summary(chenJing, RD));
        expectForbidden(summary(liuYang, "no-such-workspace"));
        fixtures.setStatus(RD, "ARCHIVED");
        Snapshot archived = snapshot();
        expectForbidden(summary(liuYang, RD));
        expectForbidden(summary(zhangWei, RD));

        assertThat(archived.members()).isEqualTo(before.members());
        assertThat(snapshot()).isEqualTo(archived);
    }

    @Test
    void withoutALiveSessionTheOverviewIsRefusedWith401AndNothingChanges() throws Exception {
        String signedOut = fixtures.signIn("wang.lei", "王磊", "研发 · Agent 组");
        identity.signOut(signedOut);
        Snapshot before = snapshot();

        mockMvc.perform(get("/enterprise-api/workspaces/{name}/summary", RD))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(""));
        summary("not-a-session", RD).andExpect(status().isUnauthorized()).andExpect(content().string(""));
        summary(signedOut, RD).andExpect(status().isUnauthorized()).andExpect(content().string(""));

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void withTheDirectoryUnavailableSignedInManagersKeepTheirNameAndOthersFallBackToNull() throws Exception {
        fixtures.member(RD, "xu.li", "manage", "2026-11-20 09:00:00");
        stubDirectory.makeUnavailable(true);

        summary(liuYang, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.managers.length()").value(2))
                .andExpect(jsonPath("$.managers[0].name").value("李娜"))
                .andExpect(jsonPath("$.managers[0].department").value("研发 · Agent 组"))
                .andExpect(jsonPath("$.managers[1].account").value("xu.li"))
                .andExpect(jsonPath("$.managers[1].name").doesNotExist())
                .andExpect(jsonPath("$.managers[1].department").doesNotExist());
    }

    private void expectForbidden(ResultActions result) throws Exception {
        result.andExpect(status().isForbidden())
                .andExpect(content().string(not(containsString("li.na"))))
                .andExpect(content().string(not(containsString("2026-11-03"))));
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

    ResultActions summary(String sessionToken, String workspace) throws Exception {
        return mockMvc.perform(get("/enterprise-api/workspaces/{name}/summary", workspace)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }
}
