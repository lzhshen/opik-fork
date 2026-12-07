package com.opik.enterprise.identity.domain.user;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The user aggregate: someone enrolled in the management service (an employee after their first sign-in, or the
 * built-in admin account), with their platform role, account status and sessions together so that "disabled or
 * deactivated means signed out" holds inside one aggregate without coordination.
 */
public final class User {

    static final Duration SESSION_LIFETIME = Duration.ofHours(12);

    private final EmployeeProfile profile;
    private PlatformRole platformRole;
    private UserStatus status;
    private final boolean builtIn;
    private final List<Session> sessions;
    private final List<Session> endedByDeactivation;
    private Instant lastLoginAt;

    private User(EmployeeProfile profile, PlatformRole platformRole, UserStatus status, boolean builtIn,
            List<Session> sessions, List<Session> endedByDeactivation, Instant lastLoginAt) {
        this.profile = profile;
        this.platformRole = platformRole;
        this.status = status;
        this.builtIn = builtIn;
        this.sessions = new ArrayList<>(sessions);
        this.endedByDeactivation = new ArrayList<>(endedByDeactivation);
        this.lastLoginAt = lastLoginAt;
    }

    /** First successful sign-in of an employee; people on the initial admin list start as platform admins (Q5). */
    public static User enroll(EmployeeProfile profile, boolean initialPlatformAdmin) {
        return new User(profile,
                initialPlatformAdmin ? PlatformRole.PLATFORM_ADMIN : PlatformRole.MEMBER,
                UserStatus.ACTIVE, false, List.of(), List.of(), null);
    }

    /** First successful sign-in of an employee; people on the initial admin list start as platform admins (Q5). */
    public static User enroll(String account, String name, String department, boolean initialPlatformAdmin) {
        return enroll(new EmployeeProfile(account, name, department), initialPlatformAdmin);
    }

    /** The deployment's emergency account: not an employee, always a platform admin (rule 5, Q5). */
    public static User builtInAdmin(String account) {
        return new User(new EmployeeProfile(account, account, ""), PlatformRole.PLATFORM_ADMIN, UserStatus.ACTIVE,
                true, List.of(), List.of(), null);
    }

    /** Rebuilds a stored user. */
    public static User of(EmployeeProfile profile, PlatformRole platformRole, UserStatus status,
            List<Session> sessions) {
        return of(profile, platformRole, status, false, sessions);
    }

    /** Rebuilds a stored user, including the built-in admin marker. */
    public static User of(EmployeeProfile profile, PlatformRole platformRole, UserStatus status, boolean builtIn,
            List<Session> sessions) {
        return of(profile, platformRole, status, builtIn, sessions, null);
    }

    /** Rebuilds a stored user with when they last signed in ({@code null} when never). */
    public static User of(EmployeeProfile profile, PlatformRole platformRole, UserStatus status, boolean builtIn,
            List<Session> sessions, Instant lastLoginAt) {
        return of(profile, platformRole, status, builtIn, sessions, List.of(), lastLoginAt);
    }

    /** Rebuilds a stored user together with the sessions their deactivation ended. */
    public static User of(EmployeeProfile profile, PlatformRole platformRole, UserStatus status, boolean builtIn,
            List<Session> sessions, List<Session> endedByDeactivation, Instant lastLoginAt) {
        return new User(profile, platformRole, status, builtIn, sessions, endedByDeactivation, lastLoginAt);
    }

    public static User restore(String account, String name, String department, PlatformRole platformRole,
            UserStatus status, boolean builtIn, List<Session> sessions) {
        return restore(account, name, department, platformRole, status, builtIn, sessions, null);
    }

    public static User restore(String account, String name, String department, PlatformRole platformRole,
            UserStatus status, boolean builtIn, List<Session> sessions, Instant lastLoginAt) {
        return of(new EmployeeProfile(account, name, department), platformRole, status, builtIn, sessions,
                lastLoginAt);
    }

    /**
     * Opens a session with the given lifetime and records {@code now} as the last sign-in; an inactive account cannot
     * sign in.
     */
    public Session openSession(String sessionId, Instant now, Duration ttl) {
        if (status != UserStatus.ACTIVE) {
            throw new UserDisabledException(account());
        }
        sessions.removeIf(session -> !session.isAlive(now));
        Session session = new Session(sessionId, now.plus(ttl));
        sessions.add(session);
        lastLoginAt = now;
        return session;
    }

    /** Opens a session for the token the browser will carry using the default lifetime. */
    public Session openSession(SessionToken token, Instant now) {
        return openSession(token.sessionId(), now, SESSION_LIFETIME);
    }

    public void closeSession(String sessionId) {
        sessions.removeIf(session -> session.id().equals(sessionId));
    }

    /** Who this session stands for right now; empty when unknown, expired, or the account is not active. */
    public Optional<Principal> principalOf(String sessionId, Instant now) {
        if (status != UserStatus.ACTIVE) {
            return Optional.empty();
        }
        return sessions.stream()
                .filter(session -> session.id().equals(sessionId) && session.isAlive(now))
                .findFirst()
                .map(session -> new Principal(profile.account(), profile.displayName(), profile.department(),
                        platformRole));
    }

    /**
     * A platform admin deactivates this person (rule 5): they cannot sign in any more and every session they hold
     * ends at once. Refused for the operator themselves, for the built-in admin, and for a platform admin when
     * {@code otherActiveEmployeePlatformAdmins} (active employee platform admins besides this one) is zero.
     */
    public void deactivate(String operatorAccount, int otherActiveEmployeePlatformAdmins) {
        if (builtIn) {
            throw new UserStatusChangeRefusedException(account(), UserStatusChangeRefusedException.Reason.BUILT_IN);
        }
        if (account().equals(operatorAccount)) {
            throw new UserStatusChangeRefusedException(account(), UserStatusChangeRefusedException.Reason.SELF);
        }
        if (platformRole == PlatformRole.PLATFORM_ADMIN && otherActiveEmployeePlatformAdmins < 1) {
            throw new UserStatusChangeRefusedException(account(),
                    UserStatusChangeRefusedException.Reason.LAST_PLATFORM_ADMIN);
        }
        status = UserStatus.DEACTIVATED;
        endedByDeactivation.addAll(sessions);
        sessions.clear();
    }

    /** Lets a deactivated person sign in again; their workspace memberships were never touched. */
    public void reactivate() {
        if (builtIn) {
            throw new UserStatusChangeRefusedException(account(), UserStatusChangeRefusedException.Reason.BUILT_IN);
        }
        status = UserStatus.ACTIVE;
        endedByDeactivation.clear();
    }

    /**
     * Whether this session was ended by deactivating its owner, who is still deactivated, and would otherwise still be
     * alive; lets the browser holding it say "your account is deactivated" instead of "signed out" (AC-3).
     */
    public boolean endedByDeactivation(String sessionId, Instant now) {
        return status == UserStatus.DEACTIVATED && endedByDeactivation.stream()
                .anyMatch(session -> session.id().equals(sessionId) && session.isAlive(now));
    }

    /**
     * {@code changePlatformRole}: another platform admin grants or takes back platform admin (rule 1). Nobody changes
     * their own role, the built-in admin account stays as it is, and taking it back from the last active employee
     * platform admin is refused ({@code otherActivePlatformAdmins} leaves out this person and the built-in admin).
     * Workspace memberships are not touched, so a former platform admin is back to the roles they held there.
     */
    public void changePlatformRole(String operatorAccount, PlatformRole targetRole, int otherActivePlatformAdmins) {
        if (builtIn) {
            throw new BuiltInAdminImmutableException(account());
        }
        if (account().equals(operatorAccount)) {
            throw new CannotChangeOwnPlatformRoleException(account());
        }
        if (platformRole == PlatformRole.PLATFORM_ADMIN && targetRole != PlatformRole.PLATFORM_ADMIN
                && otherActivePlatformAdmins < 1) {
            throw new LastPlatformAdminException(account());
        }
        platformRole = targetRole;
    }

    public String account() {
        return profile.account();
    }

    public String name() {
        return profile.displayName();
    }

    public String department() {
        return profile.department();
    }

    public EmployeeProfile profile() {
        return profile;
    }

    public PlatformRole platformRole() {
        return platformRole;
    }

    public UserStatus status() {
        return status;
    }

    public boolean builtIn() {
        return builtIn;
    }

    /** When the person last signed in; signing out keeps it. Empty when they never have. */
    public Optional<Instant> lastLoginAt() {
        return Optional.ofNullable(lastLoginAt);
    }

    public List<Session> sessions() {
        return List.copyOf(sessions);
    }

    /** Sessions ended by deactivating this person; empty once reactivated. */
    public List<Session> sessionsEndedByDeactivation() {
        return List.copyOf(endedByDeactivation);
    }
}
