package com.opik.enterprise.identity.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.north.local.SignInResult;
import com.opik.enterprise.identity.pl.VerifiedEmployee;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * US-ADM-01 AC-5 through {@code GET /enterprise-api/users/summary} ({@code getUserSummary}): the users card counts
 * the enrolled employees and those who signed in within the last 7 days; the built-in admin is in neither. Real MySQL,
 * fixtures.md people, a clock the test moves (today is 2026-12-02).
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.built-in-admin.enabled=true",
        "enterprise.identity.built-in-admin.password=" + UserSummaryTest.ADMIN_PASSWORD})
@AutoConfigureMockMvc
@Import({MySqlTestcontainer.class, UserSummaryTest.MovableClock.class})
class UserSummaryTest {

    static final String ADMIN_PASSWORD = "Adm1n-Pa55word";
    private static final Instant TODAY = Instant.parse("2026-12-02T09:00:00Z");

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    MovableClock.Hands clock;

    String zhangWei;
    String liNa;

    @BeforeEach
    void seed() {
        // One Spring context shares the schema: start every case with nobody enrolled.
        jdbc.update("DELETE FROM identity_session");
        jdbc.update("DELETE FROM identity_user");
        // fixtures.md: nine enrolled employees, signed in at different times.
        signInAt(TODAY.minus(Duration.ofDays(20)), "ma.chao", "马超", "运营部");
        signInAt(TODAY.minus(Duration.ofDays(10)), "he.fang", "何芳", "测试部");
        signInAt(TODAY.minus(Duration.ofDays(7)).minusSeconds(1), "gao.peng", "高鹏", "研发 · Agent 组");
        signInAt(TODAY.minus(Duration.ofDays(7)).plus(Duration.ofHours(1)), "xu.li", "徐丽", "数据科学部");
        signInAt(TODAY, "wang.lei", "王磊", "研发 · Agent 组");
        signInAt(TODAY, "liu.yang", "刘洋", "产品部");
        signInAt(TODAY, "zhou.ting", "周婷", "客服部");
        liNa = signInAt(TODAY, "li.na", "李娜", "研发 · Agent 组");
        zhangWei = signInAt(TODAY, "zhang.wei", "张伟", "AI 平台部");
    }

    @Test
    void ac5TheUsersCardCountsTheNineEmployeesAndThoseWhoSignedInWithinSevenDays() throws Exception {
        userSummary(zhangWei)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(9))
                .andExpect(jsonPath("$.activeLast7DaysCount").value(6));
    }

    @Test
    void theBuiltInAdminSigningInCountsNeitherAsAUserNorAsActive() throws Exception {
        String admin = ((SignInResult.SignedIn) identity.signInAsBuiltInAdmin("admin", ADMIN_PASSWORD)).sessionToken();

        userSummary(admin)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(9))
                .andExpect(jsonPath("$.activeLast7DaysCount").value(6));
    }

    @Test
    void signingOutStillCountsAsHavingSignedInWithinSevenDays() throws Exception {
        identity.signOut(liNa);

        userSummary(zhangWei)
                .andExpect(jsonPath("$.totalCount").value(9))
                .andExpect(jsonPath("$.activeLast7DaysCount").value(6));
    }

    @Test
    void theSevenDaysMoveOnWithTheClock() throws Exception {
        clock.set(TODAY.plus(Duration.ofHours(2)));

        userSummary(zhangWei)
                .andExpect(jsonPath("$.totalCount").value(9))
                .andExpect(jsonPath("$.activeLast7DaysCount").value(5));
    }

    @Test
    void aWorkspaceManagerOrMemberAskingDirectlyIsRefusedWith403AndNothingChanges() throws Exception {
        List<Map<String, Object>> before = users();

        for (String refused : List.of(liNa, identityOf("wang.lei"))) {
            userSummary(refused)
                    .andExpect(status().isForbidden())
                    .andExpect(content().string(not(containsString("Count"))));
        }

        assertThat(users()).isEqualTo(before);
    }

    @Test
    void withoutALiveSessionTheSummaryAnswers401AndNothingChanges() throws Exception {
        String signedOut = signInAt(TODAY, "zhang.wei", "张伟", "AI 平台部");
        identity.signOut(signedOut);
        List<Map<String, Object>> before = users();

        mockMvc.perform(get("/enterprise-api/users/summary")).andExpect(status().isUnauthorized());
        for (String session : List.of("not-a-session", signedOut)) {
            userSummary(session).andExpect(status().isUnauthorized());
        }

        assertThat(users()).isEqualTo(before);
    }

    private String identityOf(String account) {
        return signInAt(TODAY, account, account, "fixtures");
    }

    private List<Map<String, Object>> users() {
        return jdbc.queryForList("SELECT account, platform_role, status, last_login_at FROM identity_user"
                + " ORDER BY account");
    }

    private String signInAt(Instant when, String account, String name, String department) {
        clock.set(when);
        String token = identity.signIn(new VerifiedEmployee(account, name, department)).token();
        clock.set(TODAY);
        return token;
    }

    private ResultActions userSummary(String sessionToken) throws Exception {
        return mockMvc.perform(get("/enterprise-api/users/summary")
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    /** The service's clock, set by the test, so "the last 7 days" has an exact edge. */
    @TestConfiguration(proxyBeanMethods = false)
    static class MovableClock {

        @Bean
        @Primary
        Hands movableClock() {
            return new Hands();
        }

        static final class Hands extends Clock {

            private volatile Instant now = TODAY;

            void set(Instant instant) {
                now = instant;
            }

            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now;
            }
        }
    }
}
