package com.opik.enterprise.identity.north.local;

import com.opik.enterprise.identity.domain.user.EmployeeProfile;
import com.opik.enterprise.identity.domain.user.Session;
import com.opik.enterprise.identity.domain.user.SessionToken;
import com.opik.enterprise.identity.domain.user.User;
import com.opik.enterprise.identity.pl.SessionPrincipal;
import com.opik.enterprise.identity.pl.SessionTicket;
import com.opik.enterprise.identity.pl.VerifiedEmployee;
import com.opik.enterprise.identity.south.port.UserRepository;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Identity and sessions as seen by the other contexts and by the sign-in entry points. */
@Service
public class IdentityAppService {

    private final UserRepository users;
    private final Clock clock;
    private final Set<String> initialPlatformAdmins;

    IdentityAppService(UserRepository users, Clock clock,
            @Value("${enterprise.identity.initial-platform-admins:}") List<String> initialPlatformAdmins) {
        this.users = users;
        this.clock = clock;
        this.initialPlatformAdmins = Set.copyOf(initialPlatformAdmins.stream().map(String::trim)
                .filter(account -> !account.isEmpty()).toList());
    }

    /**
     * Signs in an employee the identity source has already verified: enrolls them on first sign-in (as platform admin
     * when the deployment lists them as an initial platform admin) and opens a session.
     */
    @Transactional
    public SessionTicket signIn(VerifiedEmployee employee) {
        User user = users.findByAccount(employee.account())
                .orElseGet(() -> User.enroll(
                        new EmployeeProfile(employee.account(), employee.displayName(), employee.department()),
                        initialPlatformAdmins.contains(employee.account())));
        SessionToken token = SessionToken.generate();
        Session session = user.openSession(token, clock.instant());
        users.save(user);
        return new SessionTicket(token.value(), session.expiresAt());
    }

    /** Who this session token belongs to; empty when the session is unknown, expired or the account deactivated. */
    @Transactional(readOnly = true)
    public Optional<SessionPrincipal> resolveSession(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return Optional.empty();
        }
        String sessionId = new SessionToken(sessionToken).sessionId();
        return users.findBySessionId(sessionId)
                .flatMap(user -> user.principalOf(sessionId, clock.instant()))
                .map(principal -> new SessionPrincipal(principal.account(), principal.platformAdmin()));
    }
}
