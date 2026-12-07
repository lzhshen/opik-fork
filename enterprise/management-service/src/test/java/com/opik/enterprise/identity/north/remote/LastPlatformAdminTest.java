package com.opik.enterprise.identity.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.north.local.SignInResult;
import com.opik.enterprise.identity.pl.PlatformRoleChanged;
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
 * US-USR-02 AC-4 with the built-in admin account switched on: it is a platform admin too, so it gets past the entry
 * check, but it does not count towards "at least one employee platform admin" (rule 1, rule 5). Neither does a
 * deactivated platform admin. Real MySQL.
 */
@SpringBootTest(properties = {
        "enterprise.identity.provider=stub",
        "enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=local",
        "enterprise.identity.directory-seed=classpath:directory/sample-employees.csv",
        "enterprise.identity.built-in-admin.enabled=true",
        "enterprise.identity.built-in-admin.password=" + LastPlatformAdminTest.ADMIN_PASSWORD})
@AutoConfigureMockMvc
@RecordApplicationEvents
@Import(MySqlTestcontainer.class)
class LastPlatformAdminTest {

    static final String ADMIN_PASSWORD = "Adm1n-Pa55word";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    ApplicationEvents events;

    String admin;

    @BeforeEach
    void signInFixturesPeopleAndTheBuiltInAdmin() {
        // One Spring context shares the schema: start every test from fixtures.md.
        jdbc.update("DELETE FROM identity_session");
        jdbc.update("DELETE FROM identity_user");
        UsersTest.SIGNED_IN.forEach(identity::signIn);
        admin = ((SignInResult.SignedIn) identity.signInAsBuiltInAdmin("admin", ADMIN_PASSWORD)).sessionToken();
        events.clear();
    }

    @Test
    void ac4TheBuiltInAdminCannotMakeTheOnlyEmployeePlatformAdminAMember() throws Exception {
        List<Map<String, Object>> before = everyonesPlatformRole();

        changeRole("zhang.wei", "MEMBER")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LAST_PLATFORM_ADMIN"));

        assertThat(everyonesPlatformRole()).isEqualTo(before);
        assertThat(events.stream(PlatformRoleChanged.class)).isEmpty();
    }

    @Test
    void ac4ADeactivatedPlatformAdminDoesNotCountAsAnotherOne() throws Exception {
        jdbc.update("UPDATE identity_user SET platform_role = 'PLATFORM_ADMIN', status = 'DEACTIVATED'"
                + " WHERE account = 'lin.yue'");
        List<Map<String, Object>> before = everyonesPlatformRole();

        changeRole("zhang.wei", "MEMBER").andExpect(status().isConflict());

        assertThat(everyonesPlatformRole()).isEqualTo(before);
    }

    @Test
    void theBuiltInAdminCanGrantAndTakeBackWhileAnotherEmployeeAdminRemains() throws Exception {
        changeRole("li.na", "PLATFORM_ADMIN").andExpect(status().isOk());
        changeRole("zhang.wei", "MEMBER").andExpect(status().isOk());

        assertThat(platformRoleOf("zhang.wei")).isEqualTo("MEMBER");
        assertThat(platformRoleOf("li.na")).isEqualTo("PLATFORM_ADMIN");
    }

    @Test
    void theBuiltInAdminAccountsOwnPlatformRoleCannotBeChanged() throws Exception {
        String liNa = identity.signIn(UsersTest.SIGNED_IN.get(1)).token();
        changeRole("li.na", "PLATFORM_ADMIN").andExpect(status().isOk());
        List<Map<String, Object>> before = everyonesPlatformRole();

        mockMvc.perform(put("/enterprise-api/users/admin/platform-role")
                        .cookie(new Cookie(BrowserSignIn.SESSION_COOKIE, liNa))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"platformRole\":\"MEMBER\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUILT_IN_ADMIN_IMMUTABLE"));

        assertThat(everyonesPlatformRole()).isEqualTo(before);
    }

    private ResultActions changeRole(String target, String platformRole) throws Exception {
        return mockMvc.perform(put("/enterprise-api/users/" + target + "/platform-role")
                .cookie(new Cookie(BrowserSignIn.SESSION_COOKIE, admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"platformRole\":\"" + platformRole + "\"}"));
    }

    private String platformRoleOf(String account) {
        return jdbc.queryForObject("SELECT platform_role FROM identity_user WHERE account = ?", String.class, account);
    }

    private List<Map<String, Object>> everyonesPlatformRole() {
        return jdbc.queryForList("SELECT account, platform_role, status FROM identity_user ORDER BY account");
    }
}
