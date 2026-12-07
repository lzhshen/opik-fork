package com.opik.enterprise.identity.north.remote;

import static com.opik.enterprise.identity.north.remote.BrowserSignIn.SESSION_COOKIE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.south.adapter.StubIdentityProviderAdapter;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** EN-02 AC-1, example 「替身」: with the stub configured, signing in answers the sample person's name and department. */
@SpringBootTest(properties = "enterprise.identity.provider=stub")
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class StubSignInTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    StubIdentityProviderAdapter stubIdentitySource;

    private BrowserSignIn browser;

    @BeforeEach
    void setUp() {
        browser = new BrowserSignIn(mockMvc);
    }

    @Test
    void signsInASamplePersonWithTheirNameAndDepartment() throws Exception {
        BrowserSignIn.Step start = browser.start("li.na");
        MockHttpServletResponse landed = browser.callback(start.redirect(), start.cookies());

        assertThat(landed.getStatus()).isEqualTo(302);
        Cookie session = landed.getCookie(SESSION_COOKIE);
        assertThat(session).isNotNull();
        assertThat(session.isHttpOnly()).isTrue();

        mockMvc.perform(get("/enterprise-api/auth/me").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account").value("li.na"))
                .andExpect(jsonPath("$.name").value("李娜"))
                .andExpect(jsonPath("$.department").value("研发 · Agent 组"))
                .andExpect(jsonPath("$.platformRole").value("MEMBER"));
    }

    @Test
    void refusesWhoAmIWithoutASession() throws Exception {
        mockMvc.perform(get("/enterprise-api/auth/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/enterprise-api/auth/me").cookie(new Cookie(SESSION_COOKIE, "forged")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectedByTheIdentitySourceOpensNoSessionAndEnrollsNobody() throws Exception {
        BrowserSignIn.Step start = browser.start("wu.qiang");
        MockHttpServletResponse landed = browser.callback(start.redirect(), start.cookies());

        assertThat(landed.getStatus()).isEqualTo(302);
        assertThat(landed.getRedirectedUrl()).contains("/login").contains("signInError=rejected");
        assertThat(landed.getCookie(SESSION_COOKIE)).isNull();
        assertThat(enrolled("wu.qiang")).isZero();
    }

    @Test
    void anIdentitySourceTimeoutOpensNoSessionAndEnrollsNobody() throws Exception {
        stubIdentitySource.timeOutSignIns(true);
        try {
            BrowserSignIn.Step start = browser.start("xu.li");
            MockHttpServletResponse landed = browser.callback(start.redirect(), start.cookies());

            assertThat(landed.getRedirectedUrl()).contains("signInError=timed_out");
            assertThat(landed.getCookie(SESSION_COOKIE)).isNull();
            assertThat(enrolled("xu.li")).isZero();
        } finally {
            stubIdentitySource.timeOutSignIns(false);
        }
    }

    @Test
    void refusesACallbackThatDoesNotCarryTheStateItWasStartedWith() throws Exception {
        BrowserSignIn.Step start = browser.start("zhao.min");
        MockHttpServletResponse landed = browser.callback(start.redirect());

        assertThat(landed.getCookie(SESSION_COOKIE)).isNull();
        assertThat(enrolled("zhao.min")).isZero();
    }

    private int enrolled(String account) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM identity_user WHERE account = ?", Integer.class, account);
    }
}
