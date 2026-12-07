package com.opik.enterprise.identity.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.domain.user.LastPlatformAdminException;
import com.opik.enterprise.identity.domain.user.PlatformRole;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.pl.PlatformRoleChanged;
import com.opik.enterprise.identity.pl.VerifiedEmployee;
import jakarta.servlet.http.Cookie;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-USR-02 through {@code PUT /enterprise-api/users/{account}/platform-role}: a platform admin grants or takes back
 * someone else's platform admin role. Real MySQL; the nine people of fixtures.md sign in like a real login and li.na
 * holds her fixtures.md memberships (rd-agent-platform Manage, cs-chatbot Write).
 */
@SpringBootTest(properties = {
        "enterprise.identity.provider=stub",
        "enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=local",
        "enterprise.identity.directory-seed=classpath:directory/sample-employees.csv",
        "enterprise.identity.built-in-admin.enabled=false"})
@AutoConfigureMockMvc
@RecordApplicationEvents
@Import(MySqlTestcontainer.class)
class ChangePlatformRoleTest {

    static final String RD = "rd-agent-platform";
    static final String CS = "cs-chatbot";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    ApplicationEvents events;

    Map<String, String> sessions;

    @BeforeEach
    void seedFixtures() {
        // One Spring context shares the schema: start every test from fixtures.md.
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        jdbc.update("DELETE FROM identity_session");
        jdbc.update("DELETE FROM identity_user");
        workspace(RD, "2026-11-03 09:00:00");
        workspace(CS, "2026-11-08 09:00:00");
        member(RD, "li.na", "manage");
        member(CS, "li.na", "write");
        sessions = new HashMap<>();
        UsersTest.SIGNED_IN.forEach(employee -> sessions.put(employee.account(), signIn(employee.account())));
        events.clear();
    }

    @Test
    void ac1ZhangWeiMakesLiNaAPlatformAdminWhoThenEntersTheAdminConsole() throws Exception {
        changeRole("zhang.wei", "li.na", "PLATFORM_ADMIN")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account").value("li.na"))
                .andExpect(jsonPath("$.name").value("李娜"))
                .andExpect(jsonPath("$.platformRole").value("PLATFORM_ADMIN"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        assertThat(platformRoleOf("li.na")).isEqualTo("PLATFORM_ADMIN");
        assertThat(events.stream(PlatformRoleChanged.class))
                .extracting(PlatformRoleChanged::operatorAccount, PlatformRoleChanged::targetAccount,
                        PlatformRoleChanged::previousRole, PlatformRoleChanged::newRole)
                .containsExactly(tuple("zhang.wei", "li.na", "MEMBER", "PLATFORM_ADMIN"));

        String again = signIn("li.na");
        mockMvc.perform(as(again, get("/enterprise-api/auth/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.platformRole").value("PLATFORM_ADMIN"));
        mockMvc.perform(as(again, get("/enterprise-api/workspaces"))).andExpect(status().isOk());
        mockMvc.perform(as(sessions.get("li.na"), get("/enterprise-api/users"))).andExpect(status().isOk());
    }

    @Test
    void ac2TakingItBackShutsLiNaOutOfTheAdminConsoleAndLeavesHerWorkspaceRoles() throws Exception {
        changeRole("zhang.wei", "li.na", "PLATFORM_ADMIN").andExpect(status().isOk());
        events.clear();

        changeRole("zhang.wei", "li.na", "MEMBER")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.platformRole").value("MEMBER"));

        assertThat(platformRoleOf("li.na")).isEqualTo("MEMBER");
        assertThat(events.stream(PlatformRoleChanged.class))
                .extracting(PlatformRoleChanged::previousRole, PlatformRoleChanged::newRole)
                .containsExactly(tuple("PLATFORM_ADMIN", "MEMBER"));
        mockMvc.perform(as(sessions.get("li.na"), get("/enterprise-api/workspaces")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PLATFORM_ADMIN_ONLY"));
        mockMvc.perform(as(sessions.get("li.na"), get("/enterprise-api/workspaces/mine")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.name=='" + RD + "')].role").value("Manage"))
                .andExpect(jsonPath("$[?(@.name=='" + CS + "')].role").value("Write"));
        assertThat(jdbc.queryForList("SELECT w.name, m.role_id FROM workspace_member m JOIN workspace w"
                + " ON w.id = m.workspace_id WHERE m.account = 'li.na' ORDER BY w.name"))
                .extracting(row -> row.get("name") + "=" + row.get("role_id"))
                .containsExactly(CS + "=write", RD + "=manage");
    }

    @Test
    void ac3ZhangWeiCannotMakeHimselfAMemberAndNothingChanges() throws Exception {
        changeRole("li.na", "PLATFORM_ADMIN");
        List<Map<String, Object>> before = everyonesPlatformRole();

        changeRole("zhang.wei", "zhang.wei", "MEMBER")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CANNOT_MODIFY_SELF"));

        assertThat(everyonesPlatformRole()).isEqualTo(before);
        assertThat(events.stream(PlatformRoleChanged.class)).isEmpty();
    }

    @Test
    void ac4WithZhangWeiTheOnlyPlatformAdminAndNoBuiltInAdminNobodyCanMakeHimAMember() throws Exception {
        List<Map<String, Object>> before = everyonesPlatformRole();
        String toMember = "{\"platformRole\":\"MEMBER\"}";

        mockMvc.perform(put("/enterprise-api/users/zhang.wei/platform-role")
                        .contentType(MediaType.APPLICATION_JSON).content(toMember))
                .andExpect(status().isUnauthorized());
        changeRole("zhang.wei", "zhang.wei", "MEMBER").andExpect(status().isBadRequest());
        changeRole("li.na", "zhang.wei", "MEMBER")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PLATFORM_ADMIN_ONLY"));

        assertThat(platformRoleOf("zhang.wei")).isEqualTo("PLATFORM_ADMIN");
        assertThat(everyonesPlatformRole()).isEqualTo(before);
        assertThat(events.stream(PlatformRoleChanged.class)).isEmpty();
    }

    @Test
    void someoneWhoNeverSignedInHasNoPlatformRoleToChange() throws Exception {
        List<Map<String, Object>> before = everyonesPlatformRole();

        changeRole("zhang.wei", "wu.qiang", "PLATFORM_ADMIN")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));

        assertThat(everyonesPlatformRole()).isEqualTo(before);
    }

    @ParameterizedTest(name = "body {0} is refused with 400")
    @ValueSource(strings = {"{}", "{\"platformRole\":\"OWNER\"}", "{\"platformRole\":null}"})
    void aMissingOrUnknownPlatformRoleIsRefusedWith400(String body) throws Exception {
        List<Map<String, Object>> before = everyonesPlatformRole();

        mockMvc.perform(as(sessions.get("zhang.wei"), put("/enterprise-api/users/li.na/platform-role"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        assertThat(everyonesPlatformRole()).isEqualTo(before);
        assertThat(events.stream(PlatformRoleChanged.class)).isEmpty();
    }

    @Test
    void ac4TwoAdminsDemotingEachOtherAtOnceLeaveOneOfThemAPlatformAdmin() throws Exception {
        for (int round = 0; round < 20; round++) {
            changeRole("li.na", "PLATFORM_ADMIN");
            CountDownLatch start = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                List<Future<?>> attempts = List.of(
                        pool.submit(() -> demoteAfter(start, "zhang.wei", "li.na")),
                        pool.submit(() -> demoteAfter(start, "li.na", "zhang.wei")));
                start.countDown();
                for (Future<?> attempt : attempts) {
                    attempt.get(30, TimeUnit.SECONDS);
                }
            } finally {
                pool.shutdownNow();
            }

            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM identity_user WHERE built_in = FALSE"
                    + " AND platform_role = 'PLATFORM_ADMIN'", Integer.class))
                    .as("employee platform admins after round %d", round)
                    .isEqualTo(1);
            jdbc.update("UPDATE identity_user SET platform_role = 'PLATFORM_ADMIN' WHERE account = 'zhang.wei'");
        }
    }

    private Void demoteAfter(CountDownLatch start, String operator, String target) throws InterruptedException {
        start.await();
        try {
            identity.changePlatformRole(operator, target, PlatformRole.MEMBER);
        } catch (LastPlatformAdminException refused) {
            // the other demotion went first
        }
        return null;
    }

    @ParameterizedTest(name = "li.na making {0} a platform admin is refused with 403")
    @ValueSource(strings = {"li.na", "wang.lei"})
    void ac5AnOrdinaryMemberCannotChangeAnyonesPlatformRole(String target) throws Exception {
        List<Map<String, Object>> before = everyonesPlatformRole();
        int sessionsBefore = jdbc.queryForObject("SELECT COUNT(*) FROM identity_session", Integer.class);

        changeRole("li.na", target, "PLATFORM_ADMIN")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PLATFORM_ADMIN_ONLY"));

        assertThat(everyonesPlatformRole()).isEqualTo(before);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM identity_session", Integer.class))
                .isEqualTo(sessionsBefore);
        assertThat(events.stream(PlatformRoleChanged.class)).isEmpty();
    }

    @Test
    void ac5WithoutALiveSessionTheChangeIsRefusedWith401AndNothingChanges() throws Exception {
        List<Map<String, Object>> before = everyonesPlatformRole();
        String toAdmin = "{\"platformRole\":\"PLATFORM_ADMIN\"}";

        mockMvc.perform(put("/enterprise-api/users/li.na/platform-role")
                        .contentType(MediaType.APPLICATION_JSON).content(toAdmin))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(as("not-a-session", put("/enterprise-api/users/li.na/platform-role"))
                        .contentType(MediaType.APPLICATION_JSON).content(toAdmin))
                .andExpect(status().isUnauthorized());

        assertThat(everyonesPlatformRole()).isEqualTo(before);
        assertThat(events.stream(PlatformRoleChanged.class)).isEmpty();
    }

    /** Arranges the target's platform role the way another admin would, without recording it as the act tested. */
    private void changeRole(String target, String platformRole) throws Exception {
        changeRole("zhang.wei", target, platformRole).andExpect(status().isOk());
        events.clear();
    }

    private ResultActions changeRole(String operator, String target, String platformRole) throws Exception {
        return mockMvc.perform(as(sessions.get(operator), put("/enterprise-api/users/" + target + "/platform-role"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"platformRole\":\"" + platformRole + "\"}"));
    }

    private String signIn(String account) {
        VerifiedEmployee employee = UsersTest.SIGNED_IN.stream()
                .filter(person -> person.account().equals(account))
                .findFirst()
                .orElseThrow();
        return identity.signIn(employee).token();
    }

    private String platformRoleOf(String account) {
        return jdbc.queryForObject("SELECT platform_role FROM identity_user WHERE account = ?", String.class, account);
    }

    private List<Map<String, Object>> everyonesPlatformRole() {
        return jdbc.queryForList("SELECT account, platform_role, status FROM identity_user ORDER BY account");
    }

    private void workspace(String name, String createdAt) {
        jdbc.update("INSERT INTO workspace (id, name, status, created_at) VALUES (UUID(), ?, 'ACTIVE', ?)", name,
                createdAt);
    }

    private void member(String workspace, String account, String roleId) {
        jdbc.update("INSERT INTO workspace_member (workspace_id, account, role_id) "
                + "SELECT id, ?, ? FROM workspace WHERE name = ?", account, roleId, workspace);
    }

    private static MockHttpServletRequestBuilder as(String sessionToken, MockHttpServletRequestBuilder request) {
        return request.cookie(new Cookie(BrowserSignIn.SESSION_COOKIE, sessionToken));
    }
}
