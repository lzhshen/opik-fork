package com.opik.enterprise.identity.domain.user;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Someone enrolled in the management service: an employee after their first sign-in, or the built-in admin account.
 * Sessions live inside the aggregate so that "a disabled user has no live session" holds without coordination.
 */
public final class User {

    private final String account;
    private final String name;
    private final String department;
    private final PlatformRole platformRole;
    private final UserStatus status;
    private final boolean builtIn;
    private final List<Session> sessions;

    private User(String account, String name, String department, PlatformRole platformRole, UserStatus status,
            boolean builtIn, List<Session> sessions) {
        this.account = account;
        this.name = name;
        this.department = department;
        this.platformRole = platformRole;
        this.status = status;
        this.builtIn = builtIn;
        this.sessions = new ArrayList<>(sessions);
    }

    /** First successful sign-in of an employee; people on the initial admin list start as platform admins (Q5). */
    public static User enroll(String account, String name, String department, boolean initialPlatformAdmin) {
        return new User(account, name, department,
                initialPlatformAdmin ? PlatformRole.PLATFORM_ADMIN : PlatformRole.MEMBER,
                UserStatus.ACTIVE, false, List.of());
    }

    /** The deployment's emergency account: not an employee, always a platform admin (rule 5, Q5). */
    public static User builtInAdmin(String account) {
        return new User(account, account, "", PlatformRole.PLATFORM_ADMIN, UserStatus.ACTIVE, true, List.of());
    }

    public static User restore(String account, String name, String department, PlatformRole platformRole,
            UserStatus status, boolean builtIn, List<Session> sessions) {
        return new User(account, name, department, platformRole, status, builtIn, sessions);
    }

    public Session openSession(String sessionId, Instant now, Duration ttl) {
        if (status == UserStatus.DISABLED) {
            throw new UserDisabledException(account);
        }
        sessions.removeIf(session -> !session.isAlive(now));
        Session session = new Session(sessionId, now.plus(ttl));
        sessions.add(session);
        return session;
    }

    public void closeSession(String sessionId) {
        sessions.removeIf(session -> session.id().equals(sessionId));
    }

    /** Who this session stands for right now; empty when it is unknown, expired, or the user is disabled. */
    public Optional<Principal> principalOf(String sessionId, Instant now) {
        if (status == UserStatus.DISABLED) {
            return Optional.empty();
        }
        return sessions.stream()
                .filter(session -> session.id().equals(sessionId) && session.isAlive(now))
                .findFirst()
                .map(session -> new Principal(account, name, department, platformRole));
    }

    public String account() {
        return account;
    }

    public String name() {
        return name;
    }

    public String department() {
        return department;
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

    public List<Session> sessions() {
        return List.copyOf(sessions);
    }
}
