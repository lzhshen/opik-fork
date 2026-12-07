package com.opik.enterprise.identity.north.remote;

import static com.opik.enterprise.identity.north.remote.BrowserSignIn.SESSION_COOKIE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.pl.SignInFailed;
import jakarta.servlet.http.Cookie;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

/**
 * US-USR-03 AC-2 and AC-3 at the browser's entry points: a deactivated person signing in with the company account is
 * sent to the "account deactivated" page without a session, and a session ended by deactivation is answered 401 with
 * a code the page can tell apart from an ordinary sign-out.
 */
@SpringBootTest(properties = {"enterprise.identity.provider=stub",
        "enterprise.identity.initial-platform-admins=zhang.wei"})
@AutoConfigureMockMvc
@RecordApplicationEvents
@Import(MySqlTestcontainer.class)
class DeactivatedSignInTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ApplicationEvents events;

    BrowserSignIn browser;
    Cookie zhangWei;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("DELETE FROM identity_session");
        jdbc.update("UPDATE identity_user SET status = 'ACTIVE'");
        browser = new BrowserSignIn(mockMvc);
        zhangWei = signIn("zhang.wei");
    }

    @Test
    void ac2ADeactivatedPersonSigningInLandsOnTheDeactivatedPageWithoutASession() throws Exception {
        signIn("liu.yang");
        deactivate("liu.yang");
        events.clear();

        BrowserSignIn.Step start = browser.start("liu.yang");
        MockHttpServletResponse landed = browser.callback(start.redirect(), start.cookies());

        assertThat(landed.getStatus()).isEqualTo(302);
        assertThat(landed.getRedirectedUrl()).isEqualTo("/account-disabled");
        assertThat(Arrays.stream(landed.getCookies())
                .filter(cookie -> cookie.getName().equals(SESSION_COOKIE))
                .map(Cookie::getValue))
                .allMatch(String::isEmpty);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM identity_session WHERE account = 'liu.yang'"
                + " AND ended_by_deactivation = FALSE", Integer.class)).isZero();
        assertThat(events.stream(SignInFailed.class)).singleElement().satisfies(event -> {
            assertThat(event.account()).isEqualTo("liu.yang");
            assertThat(event.reason()).isEqualTo("DISABLED");
        });
    }

    @Test
    void ac3ASessionEndedByDeactivationIsAnswered401AsDeactivated() throws Exception {
        Cookie liuYang = signIn("liu.yang");
        mockMvc.perform(get("/enterprise-api/auth/me").cookie(liuYang)).andExpect(status().isOk());

        deactivate("liu.yang");

        mockMvc.perform(get("/enterprise-api/auth/me").cookie(liuYang))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DEACTIVATED"));
    }

    @Test
    void ac3AnOrdinarilyEndedSessionIsStillJustSignedOut() throws Exception {
        Cookie signedOut = signIn("li.na");
        mockMvc.perform(post("/enterprise-api/auth/sign-out").cookie(signedOut)).andExpect(status().isNoContent());

        mockMvc.perform(get("/enterprise-api/auth/me").cookie(signedOut))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").doesNotExist());
        mockMvc.perform(get("/enterprise-api/auth/me").cookie(new Cookie(SESSION_COOKIE, "made-up")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").doesNotExist());
    }

    @Test
    void ac4OnceReactivatedTheOldSessionIsJustSignedOutAndSigningInWorksAgain() throws Exception {
        Cookie old = signIn("liu.yang");
        deactivate("liu.yang");

        mockMvc.perform(post("/enterprise-api/users/liu.yang/reactivate").cookie(zhangWei))
                .andExpect(status().isOk());

        mockMvc.perform(get("/enterprise-api/auth/me").cookie(old))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").doesNotExist());
        mockMvc.perform(get("/enterprise-api/auth/me").cookie(signIn("liu.yang")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account").value("liu.yang"));
    }

    private void deactivate(String account) throws Exception {
        mockMvc.perform(post("/enterprise-api/users/{account}/deactivate", account).cookie(zhangWei))
                .andExpect(status().isOk());
    }

    private Cookie signIn(String account) throws Exception {
        BrowserSignIn.Step start = browser.start(account);
        MockHttpServletResponse landed = browser.callback(start.redirect(), start.cookies());
        Cookie session = landed.getCookie(SESSION_COOKIE);
        assertThat(session).as(account + " signed in").isNotNull();
        return session;
    }
}
