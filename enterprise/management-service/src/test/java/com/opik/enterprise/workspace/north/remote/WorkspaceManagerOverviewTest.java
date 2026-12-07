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
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * US-OVW-02: the manager's workspace overview is put together in the browser from {@code /members} and
 * {@code /service-accounts}. Managers and platform admins get what it shows (roles, who never signed in, active and
 * pending service accounts); anyone else asking directly is refused and nothing changes. Real MySQL, fixtures.md data.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class WorkspaceManagerOverviewTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    AccessFixtures fixtures;

    @BeforeEach
    void seed() {
        // One Spring context shares the schema: start every case from fixtures.md as written.
        jdbc.update("DELETE FROM service_account_api_key");
        jdbc.update("DELETE FROM service_account");
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.workspace(RD, "ACTIVE", "2026-11-03 09:00:00");
        fixtures.workspace(CS, "ACTIVE", "2026-11-08 09:00:00");
        fixtures.member(RD, "li.na", "manage", "2026-11-03 09:00:00");
        fixtures.member(RD, "wang.lei", "write", "2026-11-05 10:30:00");
        fixtures.member(RD, "liu.yang", "read", "2026-11-12 14:00:00");
        fixtures.member(RD, "xu.li", "read", "2026-11-20 09:00:00");
        fixtures.member(CS, "chen.jing", "annotate", "2026-11-08 09:00:00");
        serviceAccount("support-agent-prod", "read", "ACTIVE", "2026-11-10 09:00:00");
        serviceAccount("ci-regression-eval", "write", "ACTIVE", "2026-11-15 09:00:00");
        serviceAccount("rag-search-prompts", "read", "PENDING_APPROVAL", "2026-12-01 09:00:00");
    }

    @AfterEach
    void cleanServiceAccounts() {
        // Other workspace tests share this schema and delete from workspace without knowing about service_account.
        jdbc.update("DELETE FROM service_account_api_key");
        jdbc.update("DELETE FROM service_account");
    }

    @ParameterizedTest
    @ValueSource(strings = {"li.na", "zhang.wei"})
    void ac1ToAc3ManagersAndPlatformAdminsGetTheRolesWhoNeverSignedInAndTheServiceAccounts(String account)
            throws Exception {
        String session = signIn(account);
        signIn("wang.lei");
        signIn("liu.yang");

        ask(session, "members")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].roleName").value("Manage"))
                .andExpect(jsonPath("$[1].roleName").value("Write"))
                .andExpect(jsonPath("$[2].roleName").value("Read"))
                .andExpect(jsonPath("$[3].account").value("xu.li"))
                .andExpect(jsonPath("$[3].name").value("徐丽"))
                .andExpect(jsonPath("$[3].roleName").value("Read"))
                .andExpect(jsonPath("$[3].neverSignedIn").value(true))
                .andExpect(jsonPath("$[0].neverSignedIn").value(false))
                .andExpect(jsonPath("$[1].neverSignedIn").value(false))
                .andExpect(jsonPath("$[2].neverSignedIn").value(false));
        ask(session, "service-accounts")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].name").value("support-agent-prod"))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$[1].name").value("ci-regression-eval"))
                .andExpect(jsonPath("$[1].status").value("ACTIVE"))
                .andExpect(jsonPath("$[2].name").value("rag-search-prompts"))
                .andExpect(jsonPath("$[2].status").value("PENDING_APPROVAL"));
    }

    @Test
    void ac5OtherMembersAndOutsidersAskingDirectlyAreRefusedWith403AndNothingChanges() throws Exception {
        List<String> refused = List.of(signIn("wang.lei"), signIn("liu.yang"), signIn("chen.jing"));
        Snapshot before = snapshot();

        for (String session : refused) {
            ask(session, "members")
                    .andExpect(status().isForbidden())
                    .andExpect(content().string(not(containsString("xu.li"))))
                    .andExpect(content().string(not(containsString("徐丽"))));
            ask(session, "service-accounts")
                    .andExpect(status().isForbidden())
                    .andExpect(content().string(not(containsString("support-agent-prod"))))
                    .andExpect(content().string(not(containsString("rag-search-prompts"))));
        }

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void ac5WithoutALiveSessionBothListsAreRefusedWith401AndNothingChanges() throws Exception {
        String signedOut = signIn("li.na");
        identity.signOut(signedOut);
        Snapshot before = snapshot();

        for (String list : List.of("members", "service-accounts")) {
            mockMvc.perform(get("/enterprise-api/workspaces/{name}/" + list, RD))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().string(""));
            ask("not-a-session", list).andExpect(status().isUnauthorized()).andExpect(content().string(""));
            ask(signedOut, list).andExpect(status().isUnauthorized()).andExpect(content().string(""));
        }

        assertThat(snapshot()).isEqualTo(before);
    }

    private String signIn(String account) {
        return switch (account) {
            case "li.na" -> fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
            case "wang.lei" -> fixtures.signIn("wang.lei", "王磊", "研发 · Agent 组");
            case "liu.yang" -> fixtures.signIn("liu.yang", "刘洋", "产品部");
            case "chen.jing" -> fixtures.signIn("chen.jing", "陈静", "客服 · 质检组");
            case "zhang.wei" -> fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
            default -> throw new IllegalArgumentException(account);
        };
    }

    private void serviceAccount(String name, String roleId, String status, String createdAt) {
        jdbc.update("INSERT INTO service_account (id, workspace_id, name, role_id, purpose, status, requested_by,"
                + " created_at) SELECT ?, id, ?, ?, '', ?, 'li.na', ? FROM workspace WHERE name = ?",
                UUID.randomUUID().toString(), name, roleId, status, createdAt, RD);
    }

    private Snapshot snapshot() {
        return new Snapshot(
                jdbc.queryForList("SELECT workspace_id, account, role_id, joined_at FROM workspace_member"
                        + " ORDER BY workspace_id, account"),
                jdbc.queryForList("SELECT id, workspace_id, name, role_id, status FROM service_account ORDER BY id"),
                jdbc.queryForList("SELECT account, display_name, department, platform_role, status FROM identity_user"
                        + " ORDER BY account"),
                jdbc.queryForObject("SELECT COUNT(*) FROM identity_session", Integer.class));
    }

    private record Snapshot(List<Map<String, Object>> members, List<Map<String, Object>> serviceAccounts,
            List<Map<String, Object>> users, int sessions) {
    }

    private ResultActions ask(String sessionToken, String list) throws Exception {
        return mockMvc.perform(get("/enterprise-api/workspaces/{name}/" + list, RD)
                .cookie(new Cookie("sessionToken", sessionToken)));
    }
}
