package com.opik.enterprise.identity.domain.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Seam 4: the User aggregate's enrolment and session rules, without Spring. */
class UserTest {

    private static final Instant NOW = Instant.parse("2026-12-07T09:00:00Z");
    private static final Duration TTL = Duration.ofHours(8);

    @Test
    void enrolsAnEmployeeOnTheInitialAdminListAsPlatformAdmin() {
        User user = User.enroll("zhang.wei", "张伟", "AI 平台部", true);

        assertThat(user.platformRole()).isEqualTo(PlatformRole.PLATFORM_ADMIN);
        assertThat(user.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.builtIn()).isFalse();
    }

    @Test
    void enrolsEveryoneElseAsMember() {
        assertThat(User.enroll("li.na", "李娜", "研发 · Agent 组", false).platformRole())
                .isEqualTo(PlatformRole.MEMBER);
    }

    @Test
    void theBuiltInAdminIsABuiltInPlatformAdmin() {
        User admin = User.builtInAdmin("admin");

        assertThat(admin.platformRole()).isEqualTo(PlatformRole.PLATFORM_ADMIN);
        assertThat(admin.builtIn()).isTrue();
    }

    @Test
    void aSessionCountsUntilItExpires() {
        User user = User.enroll("li.na", "李娜", "研发 · Agent 组", false);
        user.openSession("s-1", NOW, TTL);

        assertThat(user.principalOf("s-1", NOW.plus(TTL).minusSeconds(1)))
                .contains(new Principal("li.na", "李娜", "研发 · Agent 组", PlatformRole.MEMBER));
        assertThat(user.principalOf("s-1", NOW.plus(TTL))).isEmpty();
        assertThat(user.principalOf("unknown", NOW)).isEmpty();
    }

    @Test
    void aClosedSessionNoLongerCounts() {
        User user = User.enroll("li.na", "李娜", "研发 · Agent 组", false);
        user.openSession("s-1", NOW, TTL);

        user.closeSession("s-1");

        assertThat(user.principalOf("s-1", NOW)).isEmpty();
    }

    @Test
    void openingASessionDropsTheExpiredOnes() {
        User user = User.enroll("li.na", "李娜", "研发 · Agent 组", false);
        user.openSession("old", NOW, TTL);

        user.openSession("new", NOW.plus(TTL), TTL);

        assertThat(user.sessions()).extracting(Session::id).containsExactly("new");
    }

    @Test
    void aDisabledUserCannotOpenASessionAndOldOnesStopCounting() {
        User user = User.restore("li.na", "李娜", "研发 · Agent 组", PlatformRole.MEMBER, UserStatus.DISABLED, false,
                List.of(new Session("s-1", NOW.plus(TTL))));

        assertThat(user.principalOf("s-1", NOW)).isEmpty();
        assertThatThrownBy(() -> user.openSession("s-2", NOW, TTL)).isInstanceOf(UserDisabledException.class);
    }
}
