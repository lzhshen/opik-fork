package com.opik.enterprise.identity.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.north.local.SignInResult;
import com.opik.enterprise.identity.pl.UserDeactivated;
import com.opik.enterprise.identity.pl.UserReactivated;
import com.opik.enterprise.identity.pl.VerifiedEmployee;
import jakarta.servlet.http.Cookie;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
 * US-USR-03 through {@code POST /enterprise-api/users/{account}/deactivate} and {@code .../reactivate}: a platform
 * admin deactivates and reactivates people (rule 5). Real MySQL; people sign in like a real login.
 */
@SpringBootTest(properties = {
        "enterprise.identity.provider=stub",
        "enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=local",
        "enterprise.identity.directory-seed=classpath:directory/sample-employees.csv",
        "enterprise.identity.built-in-admin.enabled=true",
        "enterprise.identity.built-in-admin.password=" + DeactivateUsersTest.ADMIN_PASSWORD})
@AutoConfigureMockMvc
@RecordApplicationEvents
@Import(MySqlTestcontainer.class)
class DeactivateUsersTest {

    static final String ADMIN_PASSWORD = "Adm1n-Pa55word";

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
    void signInPeople() {
        // One Spring context shares the schema: everyone starts as never signed in.
        jdbc.update("DELETE FROM identity_session");
        jdbc.update("DELETE FROM identity_user");
        sessions = new HashMap<>();
        List.of(new VerifiedEmployee("zhang.wei", "张伟", "AI 平台部"),
                new VerifiedEmployee("li.na", "李娜", "研发 · Agent 组"),
                new VerifiedEmployee("liu.yang", "刘洋", "产品部"))
                .forEach(employee -> sessions.put(employee.account(), identity.signIn(employee).token()));
        events.clear();
    }

    @ParameterizedTest(name = "DoD: {0} without a live session is refused with 401 and nothing changes")
    @ValueSource(strings = {"deactivate", "reactivate"})
    void withoutALiveSessionItIsRefusedWith401AndNothingChanges(String action) throws Exception {
        List<Map<String, Object>> before = snapshot();

        mockMvc.perform(post("/enterprise-api/users/liu.yang/" + action)).andExpect(status().isUnauthorized());
        change(action, "not-a-session", "liu.yang").andExpect(status().isUnauthorized());

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(UserDeactivated.class)).isEmpty();
        assertThat(events.stream(UserReactivated.class)).isEmpty();
    }

    @ParameterizedTest(name = "DoD: an ordinary member asking to {0} is refused with 403 and nothing changes")
    @ValueSource(strings = {"deactivate", "reactivate"})
    void anOrdinaryMemberIsRefusedWith403AndNothingChanges(String action) throws Exception {
        if (action.equals("reactivate")) {
            change("deactivate", sessions.get("zhang.wei"), "liu.yang").andExpect(status().isOk());
            events.clear();
        }
        List<Map<String, Object>> before = snapshot();

        change(action, sessions.get("li.na"), "liu.yang")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PLATFORM_ADMIN_ONLY"));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(UserDeactivated.class)).isEmpty();
        assertThat(events.stream(UserReactivated.class)).isEmpty();
    }

    @Test
    void ac1ZhangWeiDeactivatesLiuYangWhoseSessionsEndAtOnce() throws Exception {
        change("deactivate", sessions.get("zhang.wei"), "liu.yang")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account").value("liu.yang"))
                .andExpect(jsonPath("$.status").value("DEACTIVATED"));

        mockMvc.perform(get("/enterprise-api/users").cookie(session("zhang.wei")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.account=='liu.yang')].status").value("DEACTIVATED"))
                .andExpect(jsonPath("$[?(@.account=='li.na')].status").value("ACTIVE"));
        mockMvc.perform(get("/enterprise-api/auth/me").cookie(session("liu.yang")))
                .andExpect(status().isUnauthorized());
        assertThat(events.stream(UserDeactivated.class)).singleElement().satisfies(event -> {
            assertThat(event.account()).isEqualTo("liu.yang");
            assertThat(event.operator()).isEqualTo("zhang.wei");
            assertThat(event.at()).isNotNull();
        });
    }

    @Test
    void ac4ZhangWeiReactivatesLiuYangWhoCanSignInAgain() throws Exception {
        change("deactivate", sessions.get("zhang.wei"), "liu.yang").andExpect(status().isOk());

        change("reactivate", sessions.get("zhang.wei"), "liu.yang")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account").value("liu.yang"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        assertThat(events.stream(UserReactivated.class)).singleElement().satisfies(event -> {
            assertThat(event.account()).isEqualTo("liu.yang");
            assertThat(event.operator()).isEqualTo("zhang.wei");
        });
        String again = identity.signIn(new VerifiedEmployee("liu.yang", "刘洋", "产品部")).token();
        mockMvc.perform(get("/enterprise-api/auth/me").cookie(new Cookie(BrowserSignIn.SESSION_COOKIE, again)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account").value("liu.yang"));
    }

    @Test
    void ac5ZhangWeiCannotDeactivateHimself() throws Exception {
        List<Map<String, Object>> before = snapshot();

        change("deactivate", sessions.get("zhang.wei"), "zhang.wei")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CANNOT_DEACTIVATE_SELF"));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(UserDeactivated.class)).isEmpty();
    }

    @Test
    void ac5TheLastEmployeePlatformAdminCannotBeDeactivatedEvenByTheBuiltInAdmin() throws Exception {
        String admin = ((SignInResult.SignedIn) identity.signInAsBuiltInAdmin("admin", ADMIN_PASSWORD))
                .sessionToken();
        List<Map<String, Object>> before = snapshot();

        change("deactivate", admin, "zhang.wei")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LAST_PLATFORM_ADMIN"));

        assertThat(snapshot()).isEqualTo(before);
        assertThat(events.stream(UserDeactivated.class)).isEmpty();
    }

    @Test
    void ac5APlatformAdminCanBeDeactivatedWhileAnotherActiveEmployeeOneRemains() throws Exception {
        jdbc.update("UPDATE identity_user SET platform_role = 'PLATFORM_ADMIN' WHERE account = 'li.na'");

        change("deactivate", sessions.get("zhang.wei"), "li.na").andExpect(status().isOk());

        change("deactivate", sessions.get("zhang.wei"), "zhang.wei").andExpect(status().isBadRequest());
    }

    @Test
    void ac5TheBuiltInAdminCannotBeDeactivated() throws Exception {
        identity.signInAsBuiltInAdmin("admin", ADMIN_PASSWORD);
        List<Map<String, Object>> before = snapshot();

        change("deactivate", sessions.get("zhang.wei"), "admin")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUILT_IN_ADMIN"));

        assertThat(snapshot()).isEqualTo(before);
    }

    @ParameterizedTest(name = "AC-5: asking to {0} someone who never signed in is answered 404")
    @ValueSource(strings = {"deactivate", "reactivate"})
    void someoneWhoNeverSignedInIsNotFound(String action) throws Exception {
        List<Map<String, Object>> before = snapshot();

        change(action, sessions.get("zhang.wei"), "wu.qiang")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));

        assertThat(snapshot()).isEqualTo(before);
    }

    private ResultActions change(String action, String sessionToken, String account) throws Exception {
        return mockMvc.perform(post("/enterprise-api/users/{account}/" + action, account)
                .cookie(new Cookie(BrowserSignIn.SESSION_COOKIE, sessionToken)));
    }

    private Cookie session(String account) {
        return new Cookie(BrowserSignIn.SESSION_COOKIE, sessions.get(account));
    }

    /** Every user's status and every session row, so a refused request is seen to change nothing. */
    private List<Map<String, Object>> snapshot() {
        return jdbc.queryForList("SELECT u.account, u.status, u.platform_role, s.id AS session_id"
                + " FROM identity_user u LEFT JOIN identity_session s ON s.account = u.account"
                + " ORDER BY u.account, s.id");
    }
}
