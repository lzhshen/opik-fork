package com.opik.enterprise.identity.domain.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Enrolment, built-in admin, and session rules of the User aggregate without Spring (design §3.3, Q5). */
class UserTest {

    private static final Instant NOW = Instant.parse("2026-12-07T09:00:00Z");
    private static final Duration TTL = Duration.ofHours(8);
    private static final EmployeeProfile ZHANG_WEI = new EmployeeProfile("zhang.wei", "张伟", "AI 平台部");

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
    void closingOneSessionLeavesThePersonsOtherSessionsCounting() {
        User user = User.enroll("li.na", "李娜", "研发 · Agent 组", false);
        user.openSession("laptop", NOW, TTL);
        user.openSession("desktop", NOW, TTL);

        user.closeSession("laptop");

        assertThat(user.principalOf("laptop", NOW)).isEmpty();
        assertThat(user.principalOf("desktop", NOW))
                .contains(new Principal("li.na", "李娜", "研发 · Agent 组", PlatformRole.MEMBER));
        assertThat(user.sessions()).extracting(Session::id).containsExactly("desktop");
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

    @Test
    void personOnTheInitialAdminListIsEnrolledAsPlatformAdmin() {
        User user = User.enroll(ZHANG_WEI, true);
        SessionToken token = SessionToken.generate();
        Session session = user.openSession(token, NOW);

        assertThat(user.platformRole()).isEqualTo(PlatformRole.PLATFORM_ADMIN);
        assertThat(user.principalOf(session.id(), NOW))
                .contains(new Principal("zhang.wei", "张伟", "AI 平台部", PlatformRole.PLATFORM_ADMIN));
        assertThat(user.principalOf(session.id(), NOW).orElseThrow().platformAdmin()).isTrue();
    }

    @Test
    void anyoneElseIsEnrolledAsMember() {
        User user = User.enroll(new EmployeeProfile("zhao.min", "赵敏", "研发 · 搜索组"), false);
        Session session = user.openSession(SessionToken.generate(), NOW);

        assertThat(user.principalOf(session.id(), NOW))
                .contains(new Principal("zhao.min", "赵敏", "研发 · 搜索组", PlatformRole.MEMBER));
        assertThat(user.principalOf(session.id(), NOW).orElseThrow().platformAdmin()).isFalse();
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

    @Test
    void usUsr01SigningInRecordsTheLatestSignInTime() {
        User user = User.enroll("gao.peng", "高鹏", "研发 · Agent 组", false);
        assertThat(user.lastLoginAt()).isEmpty();

        user.openSession("first", NOW, TTL);
        assertThat(user.lastLoginAt()).contains(NOW);

        user.openSession("second", NOW.plusSeconds(60), TTL);
        assertThat(user.lastLoginAt()).contains(NOW.plusSeconds(60));
    }

    @Test
    void usUsr01ARefusedSignInLeavesTheLastSignInTimeAlone() {
        User user = User.restore("li.na", "李娜", "研发 · Agent 组", PlatformRole.MEMBER, UserStatus.DISABLED, false,
                List.of(), NOW);

        assertThatThrownBy(() -> user.openSession("s-2", NOW.plusSeconds(60), TTL))
                .isInstanceOf(UserDisabledException.class);
        assertThat(user.lastLoginAt()).contains(NOW);
    }

    @Test
    void signingInRecordsWhenThePersonLastSignedIn() {
        User user = User.enroll("li.na", "李娜", "研发 · Agent 组", false);
        assertThat(user.lastLoginAt()).isEmpty();

        user.openSession("s-1", NOW, TTL);
        user.openSession("s-2", NOW.plus(Duration.ofDays(1)), TTL);

        assertThat(user.lastLoginAt()).contains(NOW.plus(Duration.ofDays(1)));
    }

    @Test
    void signingOutKeepsWhenThePersonLastSignedIn() {
        User user = User.enroll("li.na", "李娜", "研发 · Agent 组", false);
        user.openSession("s-1", NOW, TTL);

        user.closeSession("s-1");

        assertThat(user.lastLoginAt()).contains(NOW);
    }

    @Test
    void aRefusedSignInDoesNotCountAsSigningIn() {
        Instant before = NOW.minus(Duration.ofDays(3));
        User user = User.of(new EmployeeProfile("li.na", "李娜", "研发 · Agent 组"), PlatformRole.MEMBER,
                UserStatus.DISABLED, false, List.of(), before);

        assertThatThrownBy(() -> user.openSession("s-1", NOW, TTL)).isInstanceOf(UserDisabledException.class);
        assertThat(user.lastLoginAt()).contains(before);
    }

    // US-USR-03: deactivate and reactivate

    @Test
    void ac1DeactivatingAMemberEndsAllTheirSessionsAndKeepsThemFromSigningIn() {
        User liuYang = User.enroll("liu.yang", "刘洋", "产品部", false);
        liuYang.openSession("laptop", NOW, TTL);
        liuYang.openSession("phone", NOW, TTL);

        liuYang.deactivate("zhang.wei", 1);

        assertThat(liuYang.status()).isEqualTo(UserStatus.DEACTIVATED);
        assertThat(liuYang.sessions()).isEmpty();
        assertThat(liuYang.principalOf("laptop", NOW)).isEmpty();
        assertThatThrownBy(() -> liuYang.openSession("again", NOW, TTL)).isInstanceOf(UserDisabledException.class);
    }

    @Test
    void ac3ASessionEndedByDeactivationIsKnownAsSuchWhileOthersAreNot() {
        User liuYang = User.enroll("liu.yang", "刘洋", "产品部", false);
        liuYang.openSession("laptop", NOW, TTL);
        liuYang.openSession("closed", NOW, TTL);
        liuYang.closeSession("closed");

        liuYang.deactivate("zhang.wei", 1);

        assertThat(liuYang.endedByDeactivation("laptop", NOW)).isTrue();
        assertThat(liuYang.endedByDeactivation("closed", NOW)).isFalse();
        assertThat(liuYang.endedByDeactivation("unknown", NOW)).isFalse();
        assertThat(liuYang.endedByDeactivation("laptop", NOW.plus(TTL))).as("it would have expired anyway").isFalse();
    }

    @Test
    void ac4AReactivatedUserCanSignInAgainAndOldSessionsStayEnded() {
        User liuYang = User.enroll("liu.yang", "刘洋", "产品部", false);
        liuYang.openSession("laptop", NOW, TTL);
        liuYang.deactivate("zhang.wei", 1);

        liuYang.reactivate();

        assertThat(liuYang.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(liuYang.principalOf("laptop", NOW)).isEmpty();
        assertThat(liuYang.endedByDeactivation("laptop", NOW)).isFalse();
        liuYang.openSession("again", NOW, TTL);
        assertThat(liuYang.principalOf("again", NOW))
                .contains(new Principal("liu.yang", "刘洋", "产品部", PlatformRole.MEMBER));
    }

    @Test
    void ac5NoOneCanDeactivateThemselves() {
        User zhangWei = User.enroll("zhang.wei", "张伟", "AI 平台部", true);
        zhangWei.openSession("s-1", NOW, TTL);

        assertThatThrownBy(() -> zhangWei.deactivate("zhang.wei", 3))
                .isInstanceOfSatisfying(UserStatusChangeRefusedException.class,
                        e -> assertThat(e.reason()).isEqualTo(UserStatusChangeRefusedException.Reason.SELF));
        assertUntouched(zhangWei);
    }

    @Test
    void ac5TheLastEmployeePlatformAdminCannotBeDeactivated() {
        User zhangWei = User.enroll("zhang.wei", "张伟", "AI 平台部", true);
        zhangWei.openSession("s-1", NOW, TTL);

        assertThatThrownBy(() -> zhangWei.deactivate("admin", 0))
                .isInstanceOfSatisfying(UserStatusChangeRefusedException.class, e -> assertThat(e.reason())
                        .isEqualTo(UserStatusChangeRefusedException.Reason.LAST_PLATFORM_ADMIN));
        assertUntouched(zhangWei);
    }

    @Test
    void ac5APlatformAdminCanBeDeactivatedWhileAnotherActiveOneRemains() {
        User wangLei = User.enroll("wang.lei", "王磊", "研发 · Agent 组", true);

        wangLei.deactivate("zhang.wei", 1);

        assertThat(wangLei.status()).isEqualTo(UserStatus.DEACTIVATED);
    }

    @Test
    void ac5TheBuiltInAdminCanNeitherBeDeactivatedNorReactivated() {
        User admin = User.builtInAdmin("admin");
        admin.openSession("s-1", NOW, TTL);

        assertThatThrownBy(() -> admin.deactivate("zhang.wei", 1))
                .isInstanceOfSatisfying(UserStatusChangeRefusedException.class,
                        e -> assertThat(e.reason()).isEqualTo(UserStatusChangeRefusedException.Reason.BUILT_IN));
        assertUntouched(admin);
        assertThatThrownBy(admin::reactivate)
                .isInstanceOfSatisfying(UserStatusChangeRefusedException.class,
                        e -> assertThat(e.reason()).isEqualTo(UserStatusChangeRefusedException.Reason.BUILT_IN));
    }

    private static void assertUntouched(User user) {
        assertThat(user.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.sessions()).extracting(Session::id).containsExactly("s-1");
        assertThat(user.principalOf("s-1", NOW)).isPresent();
    }

    // US-USR-02: platform role changes

    @Test
    void usr02Ac1AnotherAdminMakesAMemberAPlatformAdmin() {
        User liNa = User.enroll("li.na", "李娜", "研发 · Agent 组", false);
        liNa.openSession("s-1", NOW, TTL);

        liNa.changePlatformRole("zhang.wei", PlatformRole.PLATFORM_ADMIN, 1);

        assertThat(liNa.platformRole()).isEqualTo(PlatformRole.PLATFORM_ADMIN);
        assertThat(liNa.principalOf("s-1", NOW))
                .contains(new Principal("li.na", "李娜", "研发 · Agent 组", PlatformRole.PLATFORM_ADMIN));
    }

    @Test
    void usr02Ac3APlatformAdminCannotChangeTheirOwnPlatformRole() {
        User zhangWei = User.enroll("zhang.wei", "张伟", "AI 平台部", true);

        assertThatThrownBy(() -> zhangWei.changePlatformRole("zhang.wei", PlatformRole.MEMBER, 1))
                .isInstanceOf(CannotChangeOwnPlatformRoleException.class);
        assertThat(zhangWei.platformRole()).isEqualTo(PlatformRole.PLATFORM_ADMIN);
    }

    @Test
    void usr02Ac4TheLastEmployeePlatformAdminCannotBeDemoted() {
        User zhangWei = User.enroll("zhang.wei", "张伟", "AI 平台部", true);

        assertThatThrownBy(() -> zhangWei.changePlatformRole("admin", PlatformRole.MEMBER, 0))
                .isInstanceOf(LastPlatformAdminException.class);
        assertThat(zhangWei.platformRole()).isEqualTo(PlatformRole.PLATFORM_ADMIN);
    }

    @Test
    void usr02Ac2APlatformAdminCanBeDemotedWhileAnotherEmployeeAdminRemains() {
        User liNa = User.enroll("li.na", "李娜", "研发 · Agent 组", true);

        liNa.changePlatformRole("zhang.wei", PlatformRole.MEMBER, 1);

        assertThat(liNa.platformRole()).isEqualTo(PlatformRole.MEMBER);
    }

    @Test
    void usr02NoOtherAdminIsNeededToGrantOrToKeepAMemberAMember() {
        User liNa = User.enroll("li.na", "李娜", "研发 · Agent 组", false);

        liNa.changePlatformRole("admin", PlatformRole.MEMBER, 0);
        assertThat(liNa.platformRole()).isEqualTo(PlatformRole.MEMBER);

        liNa.changePlatformRole("admin", PlatformRole.PLATFORM_ADMIN, 0);
        assertThat(liNa.platformRole()).isEqualTo(PlatformRole.PLATFORM_ADMIN);
    }

    @Test
    void usr02TheBuiltInAdminsPlatformRoleCannotBeChanged() {
        User admin = User.builtInAdmin("admin");

        assertThatThrownBy(() -> admin.changePlatformRole("zhang.wei", PlatformRole.MEMBER, 1))
                .isInstanceOf(BuiltInAdminImmutableException.class);
        assertThat(admin.platformRole()).isEqualTo(PlatformRole.PLATFORM_ADMIN);
    }
}
