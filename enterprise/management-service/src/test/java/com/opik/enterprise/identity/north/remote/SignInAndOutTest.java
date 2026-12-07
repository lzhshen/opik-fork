package com.opik.enterprise.identity.north.remote;

import static com.opik.enterprise.identity.north.remote.BrowserSignIn.SESSION_COOKIE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.pl.SignInFailed;
import com.opik.enterprise.identity.pl.SignedIn;
import com.opik.enterprise.identity.pl.SignedOut;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** US-AUTH-01: an employee signs in with the company account and signs out again (rule 5, rule 7). */
@SpringBootTest(properties = "enterprise.identity.provider=stub")
@AutoConfigureMockMvc
@RecordApplicationEvents
@Import(MySqlTestcontainer.class)
class SignInAndOutTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ApplicationEvents events;

    private BrowserSignIn browser;

    @BeforeEach
    void setUp() {
        browser = new BrowserSignIn(mockMvc);
    }

    @Test
    void ac2_liNaSignsInAndIsKnownByNameAndDepartment() throws Exception {
        Cookie session = signIn("li.na");

        mockMvc.perform(get("/enterprise-api/auth/me").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account").value("li.na"))
                .andExpect(jsonPath("$.name").value("李娜"))
                .andExpect(jsonPath("$.department").value("研发 · Agent 组"));
    }

    @Test
    void ac3_gaoPengIsEnrolledAsMemberOnHisFirstSignIn() throws Exception {
        assertThat(enrolled("gao.peng")).isZero();

        Cookie session = signIn("gao.peng");

        assertThat(jdbc.queryForObject("SELECT platform_role FROM identity_user WHERE account = 'gao.peng'",
                String.class)).isEqualTo("MEMBER");
        mockMvc.perform(get("/enterprise-api/auth/me").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account").value("gao.peng"))
                .andExpect(jsonPath("$.name").value("高鹏"))
                .andExpect(jsonPath("$.department").value("研发 · Agent 组"))
                .andExpect(jsonPath("$.platformRole").value("MEMBER"));
    }

    @Test
    void ac4_wuQiangRejectedByTheIdentitySourceGoesBackToLoginUnenrolled() throws Exception {
        BrowserSignIn.Step start = browser.start("wu.qiang");
        MockHttpServletResponse landed = browser.callback(start.redirect(), start.cookies());

        assertThat(landed.getStatus()).isEqualTo(302);
        assertThat(landed.getRedirectedUrl()).isEqualTo("/login?signInError=rejected");
        assertThat(landed.getCookie(SESSION_COOKIE)).isNull();
        assertThat(enrolled("wu.qiang")).isZero();
        assertThat(events.stream(SignInFailed.class))
                .extracting(SignInFailed::account, SignInFailed::reason)
                .containsExactly(tuple("wu.qiang", "REJECTED"));
        assertThat(events.stream(SignedIn.class)).isEmpty();
    }

    @Test
    void ac5_signingOutEndsTheSessionSoItIsRefusedEverywhere() throws Exception {
        Cookie session = signIn("li.na");
        mockMvc.perform(opikCallback(session)).andExpect(status().is(not(401)));

        MockHttpServletResponse signedOut = mockMvc.perform(post("/enterprise-api/auth/sign-out").cookie(session))
                .andExpect(status().isNoContent())
                .andReturn().getResponse();

        Cookie cleared = signedOut.getCookie(SESSION_COOKIE);
        assertThat(cleared).isNotNull();
        assertThat(cleared.getMaxAge()).isZero();
        assertThat(cleared.getValue()).isEmpty();
        assertThat(events.stream(SignedOut.class)).extracting(SignedOut::account).containsExactly("li.na");

        mockMvc.perform(get("/enterprise-api/auth/me").cookie(session)).andExpect(status().isUnauthorized());
        mockMvc.perform(opikCallback(session)).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/enterprise-api/auth/sign-out").cookie(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void ac5_signingOutWithoutALiveSessionIsRefusedAndChangesNothing() throws Exception {
        Cookie someoneElse = signIn("wang.lei");
        int sessionsBefore = sessions();

        mockMvc.perform(post("/enterprise-api/auth/sign-out")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/enterprise-api/auth/sign-out").cookie(new Cookie(SESSION_COOKIE, "forged")))
                .andExpect(status().isUnauthorized());

        assertThat(sessions()).isEqualTo(sessionsBefore);
        assertThat(events.stream(SignedOut.class)).isEmpty();
        mockMvc.perform(get("/enterprise-api/auth/me").cookie(someoneElse)).andExpect(status().isOk());
    }

    private MockHttpServletRequestBuilder opikCallback(Cookie session) {
        return post("/opik/auth-session").cookie(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"workspaceName\":\"rd-agent-platform\",\"path\":\"/v1/private/projects\","
                        + "\"requiredPermissions\":[\"project_data_view\"]}");
    }

    private int sessions() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM identity_session", Integer.class);
    }

    private int enrolled(String account) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM identity_user WHERE account = ?", Integer.class, account);
    }

    private Cookie signIn(String account) throws Exception {
        BrowserSignIn.Step start = browser.start(account);
        MockHttpServletResponse landed = browser.callback(start.redirect(), start.cookies());
        assertThat(landed.getStatus()).isEqualTo(302);
        Cookie session = landed.getCookie(SESSION_COOKIE);
        assertThat(session).isNotNull();
        return session;
    }
}
