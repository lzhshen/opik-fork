package com.opik.enterprise.identity.domain.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** First sign-in enrolment and whether a session still counts (design §3.3, Q5). */
class UserTest {

    private static final Instant NOW = Instant.parse("2026-12-02T09:00:00Z");
    private static final EmployeeProfile ZHANG_WEI = new EmployeeProfile("zhang.wei", "张伟", "AI 平台部");

    @Test
    void personOnTheInitialAdminListIsEnrolledAsPlatformAdmin() {
        User user = User.enroll(ZHANG_WEI, true);
        SessionToken token = SessionToken.generate();
        Session session = user.openSession(token, NOW);

        assertThat(user.platformRole()).isEqualTo(PlatformRole.PLATFORM_ADMIN);
        assertThat(user.principalOf(session.id(), NOW)).contains(new Principal("zhang.wei", true));
    }

    @Test
    void anyoneElseIsEnrolledAsMember() {
        User user = User.enroll(new EmployeeProfile("zhao.min", "赵敏", "研发 · 搜索组"), false);
        Session session = user.openSession(SessionToken.generate(), NOW);

        assertThat(user.principalOf(session.id(), NOW)).contains(new Principal("zhao.min", false));
    }

    @Test
    void sessionDoesNotCountOnceExpiredOrUnknown() {
        User user = User.enroll(ZHANG_WEI, true);
        Session session = user.openSession(SessionToken.generate(), NOW);

        assertThat(user.principalOf(session.id(), NOW.plus(Duration.ofHours(12)))).isEmpty();
        assertThat(user.principalOf("unknown-session", NOW)).isEmpty();
    }

    @Test
    void deactivatedAccountHasNoLiveSessionAndCannotSignIn() {
        Session session = new Session(SessionToken.generate().sessionId(), NOW.plus(Duration.ofHours(1)));
        User user = User.of(ZHANG_WEI, PlatformRole.PLATFORM_ADMIN, UserStatus.DEACTIVATED, List.of(session));

        assertThat(user.principalOf(session.id(), NOW)).isEmpty();
        assertThatThrownBy(() -> user.openSession(SessionToken.generate(), NOW))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void onlyTheTokenDigestIsKeptAsTheSessionId() {
        SessionToken token = SessionToken.generate();

        assertThat(token.sessionId()).hasSize(64).isNotEqualTo(token.value());
        assertThat(token.toString()).doesNotContain(token.value());
    }
}
