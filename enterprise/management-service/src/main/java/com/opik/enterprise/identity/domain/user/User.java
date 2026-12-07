package com.opik.enterprise.identity.domain.user;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The user aggregate: a person known to the platform, created at their first sign-in, with their platform role,
 * account status and sessions together so that "deactivated means signed out" holds inside one aggregate.
 */
public final class User {

    static final Duration SESSION_LIFETIME = Duration.ofHours(12);

    private final EmployeeProfile profile;
    private final PlatformRole platformRole;
    private final UserStatus status;
    private final List<Session> sessions;

    private User(EmployeeProfile profile, PlatformRole platformRole, UserStatus status, List<Session> sessions) {
        this.profile = profile;
        this.platformRole = platformRole;
        this.status = status;
        this.sessions = new ArrayList<>(sessions);
    }

    /**
     * First sign-in: the person is enrolled as a member, or as a platform admin when the deployment lists them as an
     * initial platform admin.
     */
    public static User enroll(EmployeeProfile profile, boolean initialAdmin) {
        return new User(profile, initialAdmin ? PlatformRole.PLATFORM_ADMIN : PlatformRole.MEMBER,
                UserStatus.ACTIVE, List.of());
    }

    /** Rebuilds a stored user. */
    public static User of(EmployeeProfile profile, PlatformRole platformRole, UserStatus status,
            List<Session> sessions) {
        return new User(profile, platformRole, status, sessions);
    }

    /** Opens a session for the token the browser will carry; a deactivated account cannot sign in. */
    public Session openSession(SessionToken token, Instant now) {
        if (status != UserStatus.ACTIVE) {
            throw new IllegalStateException("The account is deactivated");
        }
        Session session = new Session(token.sessionId(), now.plus(SESSION_LIFETIME));
        sessions.add(session);
        return session;
    }

    /** Whether this session still counts now: it exists, has not expired and the account is active. */
    public Optional<Principal> principalOf(String sessionId, Instant now) {
        if (status != UserStatus.ACTIVE) {
            return Optional.empty();
        }
        return sessions.stream()
                .filter(session -> session.id().equals(sessionId) && session.isAlive(now))
                .findFirst()
                .map(session -> new Principal(profile.account(), platformRole == PlatformRole.PLATFORM_ADMIN));
    }

    public String account() {
        return profile.account();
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

    public List<Session> sessions() {
        return List.copyOf(sessions);
    }
}
