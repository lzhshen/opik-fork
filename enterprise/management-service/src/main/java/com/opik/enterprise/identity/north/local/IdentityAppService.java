package com.opik.enterprise.identity.north.local;

import com.opik.enterprise.identity.domain.user.Principal;
import com.opik.enterprise.identity.domain.user.User;
import com.opik.enterprise.identity.domain.user.UserDisabledException;
import com.opik.enterprise.identity.pl.SignInFailed;
import com.opik.enterprise.identity.pl.SignedIn;
import com.opik.enterprise.identity.south.port.Authentication;
import com.opik.enterprise.identity.south.port.EmployeeProfile;
import com.opik.enterprise.identity.south.port.IdentityProviderPort;
import com.opik.enterprise.identity.south.port.UserRepository;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Identity use cases for the browser: sign in through the identity source and tell who a session belongs to. */
@Service
@EnableConfigurationProperties(IdentityProperties.class)
public class IdentityAppService {

    private final IdentityProviderPort identityProvider;
    private final UserRepository users;
    private final ApplicationEventPublisher events;
    private final IdentityProperties properties;
    private final Clock clock;

    IdentityAppService(IdentityProviderPort identityProvider, UserRepository users, ApplicationEventPublisher events,
            IdentityProperties properties, Clock clock) {
        this.identityProvider = identityProvider;
        this.users = users;
        this.events = events;
        this.properties = properties;
        this.clock = clock;
    }

    public URI signInPage(String state, String accountHint) {
        return identityProvider.signInPage(state, accountHint);
    }

    /** {@code signIn}: verify the identity source's answer, enrol on first sign-in, open a session. */
    @Transactional
    public SignInResult signIn(Map<String, String> callbackParameters) {
        Instant now = clock.instant();
        Authentication authentication = identityProvider.authenticate(callbackParameters);
        if (authentication instanceof Authentication.Failed failed) {
            return refuse(failed.account(), failed.reason().name(), now);
        }
        EmployeeProfile profile = ((Authentication.Authenticated) authentication).profile();
        User user = users.findByAccount(profile.account())
                .orElseGet(() -> User.enroll(profile.account(), profile.name(), profile.department(),
                        properties.initialPlatformAdmins().contains(profile.account())));
        return openSession(user, now);
    }

    /** {@code whoAmI}: the principal behind a session token, if the session is still alive. */
    @Transactional(readOnly = true)
    public Optional<Principal> whoAmI(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return Optional.empty();
        }
        String sessionId = SessionTokens.sessionIdOf(sessionToken);
        Instant now = clock.instant();
        return users.findBySession(sessionId).flatMap(user -> user.principalOf(sessionId, now));
    }

    private SignInResult openSession(User user, Instant now) {
        String token = SessionTokens.newToken();
        try {
            user.openSession(SessionTokens.sessionIdOf(token), now, properties.sessionTtl());
        } catch (UserDisabledException e) {
            return refuse(user.account(), "DISABLED", now);
        }
        users.save(user);
        events.publishEvent(new SignedIn(user.account(), user.builtIn(), now));
        return new SignInResult.SignedIn(token,
                user.principalOf(SessionTokens.sessionIdOf(token), now).orElseThrow());
    }

    private SignInResult refuse(String account, String reason, Instant now) {
        events.publishEvent(new SignInFailed(account, reason, now));
        return new SignInResult.Refused(reason);
    }
}
