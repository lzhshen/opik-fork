package com.opik.enterprise.identity.north.local;

import com.opik.enterprise.identity.domain.user.PlatformRole;
import com.opik.enterprise.identity.domain.user.Principal;
import com.opik.enterprise.identity.domain.user.Session;
import com.opik.enterprise.identity.domain.user.SessionToken;
import com.opik.enterprise.identity.domain.user.User;
import com.opik.enterprise.identity.domain.user.UserDisabledException;
import com.opik.enterprise.identity.pl.EmployeeDirectoryUnavailableException;
import com.opik.enterprise.identity.pl.EmployeeRecord;
import com.opik.enterprise.identity.pl.LookedUpAccount;
import com.opik.enterprise.identity.pl.PlatformRoleChanged;
import com.opik.enterprise.identity.pl.SessionPrincipal;
import com.opik.enterprise.identity.pl.SessionTicket;
import com.opik.enterprise.identity.pl.SignInFailed;
import com.opik.enterprise.identity.pl.SignedIn;
import com.opik.enterprise.identity.pl.SignedOut;
import com.opik.enterprise.identity.pl.UserCounts;
import com.opik.enterprise.identity.pl.UserDeactivated;
import com.opik.enterprise.identity.pl.UserReactivated;
import com.opik.enterprise.identity.pl.VerifiedEmployee;
import com.opik.enterprise.identity.south.port.Authentication;
import com.opik.enterprise.identity.south.port.BuiltInAdminAuthenticator;
import com.opik.enterprise.identity.south.port.DirectoryUnavailableException;
import com.opik.enterprise.identity.south.port.EmployeeDirectoryPort;
import com.opik.enterprise.identity.south.port.EmployeeProfile;
import com.opik.enterprise.identity.south.port.IdentityProviderPort;
import com.opik.enterprise.identity.south.port.IdentitySourceCatalog;
import com.opik.enterprise.identity.south.port.UserRepository;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Identity use cases for the browser and for the other contexts: sign-in, sessions, and directory search. */
@Service
@EnableConfigurationProperties(IdentityProperties.class)
public class IdentityAppService {

    private static final Duration RECENTLY_ACTIVE = Duration.ofDays(7);

    private final IdentityProviderPort identityProvider;
    private final BuiltInAdminAuthenticator builtInAdmin;
    private final IdentitySourceCatalog identitySource;
    private final EmployeeDirectoryPort directory;
    private final UserRepository users;
    private final ApplicationEventPublisher events;
    private final IdentityProperties properties;
    private final Clock clock;
    private final TransactionTemplate transaction;
    /**
     * Changes that could leave the platform without an employee platform admin run one at a time, each committed
     * before the next one counts the admins (design §3.3: two admins demoting each other at once).
     */
    private final ReentrantLock platformAdminChanges = new ReentrantLock();

    IdentityAppService(IdentityProviderPort identityProvider, BuiltInAdminAuthenticator builtInAdmin,
            IdentitySourceCatalog identitySource, EmployeeDirectoryPort directory, UserRepository users, ApplicationEventPublisher events,
            IdentityProperties properties, Clock clock, PlatformTransactionManager transactionManager) {
        this.identityProvider = identityProvider;
        this.builtInAdmin = builtInAdmin;
        this.identitySource = identitySource;
        this.directory = directory;
        this.users = users;
        this.events = events;
        this.properties = properties;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public URI signInPage(String state, String accountHint) {
        return identityProvider.signInPage(state, accountHint);
    }

    /**
     * {@code signIn}: verify the identity source's answer, enrol on first sign-in, open a session. Whoever the source
     * vouches for also joins the employee directory, so they can be found afterwards (Q2).
     */
    @Transactional
    public SignInResult signIn(Map<String, String> callbackParameters) {
        Instant now = clock.instant();
        Authentication authentication = identityProvider.authenticate(callbackParameters);
        if (authentication instanceof Authentication.Failed failed) {
            SignInResult.Reason reason = switch (failed.reason()) {
                case REJECTED -> SignInResult.Reason.REJECTED;
                case TIMED_OUT -> SignInResult.Reason.TIMED_OUT;
            };
            return refuse(failed.account(), reason, now);
        }
        EmployeeProfile profile = ((Authentication.Authenticated) authentication).profile();
        directory.enlist(profile);
        User user = users.findByAccount(profile.account())
                .orElseGet(() -> User.enroll(profile.account(), profile.name(), profile.department(),
                        properties.initialPlatformAdmins().contains(profile.account())));
        return openSession(user, now);
    }

    /**
     * Signs in an employee the identity source has already verified: enrolls them on first sign-in (as platform admin
     * when the deployment lists them as an initial platform admin) and opens a session.
     */
    @Transactional
    public SessionTicket signIn(VerifiedEmployee employee) {
        Instant now = clock.instant();
        User user = users.findByAccount(employee.account())
                .orElseGet(() -> User.enroll(employee.account(), employee.displayName(), employee.department(),
                        properties.initialPlatformAdmins().contains(employee.account())));
        SessionToken token = SessionToken.generate();
        Session session = user.openSession(token.sessionId(), now, properties.sessionTtl());
        users.save(user);
        return new SessionTicket(token.value(), session.expiresAt());
    }

    /** {@code signInAsBuiltInAdmin}: refused when the account is switched off or the password is wrong. */
    @Transactional
    public SignInResult signInAsBuiltInAdmin(String username, String password) {
        Instant now = clock.instant();
        if (!builtInAdmin.enabled()) {
            return refuse(username, SignInResult.Reason.BUILT_IN_ADMIN_DISABLED, now);
        }
        if (!builtInAdmin.verify(username, password)) {
            return refuse(username, SignInResult.Reason.BAD_CREDENTIALS, now);
        }
        User admin = users.findByAccount(BuiltInAdminAuthenticator.ACCOUNT)
                .orElseGet(() -> User.builtInAdmin(BuiltInAdminAuthenticator.ACCOUNT));
        return openSession(admin, now);
    }

    public boolean builtInAdminEnabled() {
        return builtInAdmin.enabled();
    }

    /** {@code whoAmI}: the principal behind a session token, if the session is still alive. */
    @Transactional(readOnly = true)
    public Optional<Principal> whoAmI(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return Optional.empty();
        }
        String sessionId = new SessionToken(sessionToken).sessionId();
        Instant now = clock.instant();
        return users.findBySessionId(sessionId).flatMap(user -> user.principalOf(sessionId, now));
    }

    /** Whether this token's session was ended by deactivating its owner, who is still deactivated (US-USR-03 AC-3). */
    @Transactional(readOnly = true)
    public boolean endedByDeactivation(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return false;
        }
        String sessionId = new SessionToken(sessionToken).sessionId();
        return users.findBySessionId(sessionId)
                .filter(user -> user.endedByDeactivation(sessionId, clock.instant()))
                .isPresent();
    }

    /**
     * {@code signOut}: ends the session behind this token at once, so neither the browser nor Opik's callback accepts
     * it again (rule 5). False when the token names no live session, in which case nothing changes.
     */
    @Transactional
    public boolean signOut(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return false;
        }
        String sessionId = new SessionToken(sessionToken).sessionId();
        Instant now = clock.instant();
        Optional<User> owner = users.findBySessionId(sessionId)
                .filter(user -> user.principalOf(sessionId, now).isPresent());
        if (owner.isEmpty()) {
            return false;
        }
        User user = owner.get();
        user.closeSession(sessionId);
        users.save(user);
        events.publishEvent(new SignedOut(user.account(), user.name(), now));
        return true;
    }

    /** Who this session token belongs to; empty when the session is unknown, expired or the account deactivated. */
    @Transactional(readOnly = true)
    public Optional<SessionPrincipal> resolveSession(String sessionToken) {
        return whoAmI(sessionToken)
                .map(principal -> new SessionPrincipal(principal.account(), principal.name(),
                        principal.platformAdmin()));
    }

    /**
     * {@code searchDirectory}: employees matching a name, account or department fragment, each marked as platform admin
     * (enrolled as one, or an initial platform admin not signed in yet) and as never signed in.
     */
    @Transactional(readOnly = true)
    public List<DirectoryEntry> searchDirectory(String keyword) {
        return directory.search(keyword).stream().map(employee -> {
            Optional<User> user = users.findByAccount(employee.account());
            return new DirectoryEntry(employee.account(), employee.name(), employee.department(),
                    isPlatformAdmin(employee.account(), user), user.isEmpty());
        }).toList();
    }

    /**
     * {@code listUsers}: everyone who signed in at least once, for the admin console, optionally narrowed to a name,
     * account or department fragment; the built-in admin is left out.
     */
    @Transactional(readOnly = true)
    public List<UserSummary> listUsers(String keyword) {
        return users.findEmployees().stream()
                .filter(user -> user.profile().matches(keyword))
                .map(IdentityAppService::summaryOf)
                .toList();
    }

    private static UserSummary summaryOf(User user) {
        return new UserSummary(user.account(), user.name(), user.department(), user.platformRole().name(),
                user.status().name(), user.lastLoginAt().orElse(null));
    }

    /**
     * {@code deactivateUser}: the person can no longer sign in and every session they hold ends at once (rule 5).
     * Counting the other active employee platform admins locks them until commit, so two admins deactivating each
     * other at the same moment are done one after the other and one of them is refused.
     *
     * @throws UserNotFoundException when the account never signed in
     * @throws com.opik.enterprise.identity.domain.user.UserStatusChangeRefusedException for the operator themselves,
     *         the last active employee platform admin, or the built-in admin
     */
    public UserSummary deactivateUser(String operatorAccount, String account) {
        platformAdminChanges.lock();
        try {
            return transaction.execute(status -> applyDeactivate(operatorAccount, account));
        } finally {
            platformAdminChanges.unlock();
        }
    }

    private UserSummary applyDeactivate(String operatorAccount, String account) {
        User user = users.findByAccount(account).orElseThrow(() -> new UserNotFoundException(account));
        user.deactivate(operatorAccount, users.countOtherActiveEmployeePlatformAdmins(account));
        users.save(user);
        events.publishEvent(new UserDeactivated(account, user.name(), operatorAccount, nameOf(operatorAccount),
                clock.instant()));
        return summaryOf(user);
    }

    /**
     * {@code reactivateUser}: the person may sign in again, back in the workspaces they were in.
     *
     * @throws UserNotFoundException when the account never signed in
     * @throws com.opik.enterprise.identity.domain.user.UserStatusChangeRefusedException for the built-in admin
     */
    @Transactional
    public UserSummary reactivateUser(String operatorAccount, String account) {
        User user = users.findByAccount(account).orElseThrow(() -> new UserNotFoundException(account));
        user.reactivate();
        users.save(user);
        events.publishEvent(new UserReactivated(account, user.name(), operatorAccount, nameOf(operatorAccount),
                clock.instant()));
        return summaryOf(user);
    }

    /**
     * {@code changePlatformRole}: a platform admin grants or takes back someone else's platform admin role (US-USR-02,
     * rule 1). Takes effect on the person's next request; their workspace memberships stay as they were.
     *
     * @throws UserNotFoundException when nobody signed in under {@code account}
     */
    public UserSummary changePlatformRole(String operatorAccount, String account, PlatformRole platformRole) {
        platformAdminChanges.lock();
        try {
            return transaction.execute(status -> applyPlatformRole(operatorAccount, account, platformRole));
        } finally {
            platformAdminChanges.unlock();
        }
    }

    private UserSummary applyPlatformRole(String operatorAccount, String account, PlatformRole platformRole) {
        User user = users.findByAccount(account).orElseThrow(() -> new UserNotFoundException(account));
        PlatformRole previous = user.platformRole();
        user.changePlatformRole(operatorAccount, platformRole, users.countOtherActivePlatformAdmins(account));
        users.save(user);
        if (previous != platformRole) {
            events.publishEvent(new PlatformRoleChanged(operatorAccount, nameOf(operatorAccount), account,
                    user.name(), previous.name(), platformRole.name(), clock.instant()));
        }
        return summaryOf(user);
    }

    /**
     * {@code lookUpEmployees}: name, department and whether they ever signed in, for each account in the given order.
     * People who signed in are described as enrolled; the others as the employee directory knows them. When the
     * directory is unavailable those others go without name and department, and the enrolled are unaffected.
     */
    @Transactional(readOnly = true)
    public List<EmployeeRecord> lookUpEmployees(Collection<String> accounts) {
        Map<String, EmployeeRecord> enrolled = new HashMap<>();
        accounts.forEach(account -> users.findByAccount(account).ifPresent(user ->
                enrolled.put(account, new EmployeeRecord(account, user.name(), user.department(), true))));
        Map<String, EmployeeProfile> listed = directoryEntriesOf(
                accounts.stream().filter(account -> !enrolled.containsKey(account)).toList());
        return accounts.stream()
                .map(account -> enrolled.computeIfAbsent(account, unknown -> Optional.ofNullable(listed.get(unknown))
                        .map(employee -> new EmployeeRecord(unknown, employee.name(), employee.department(), false))
                        .orElseGet(() -> new EmployeeRecord(unknown, null, null, false))))
                .toList();
    }

    private Map<String, EmployeeProfile> directoryEntriesOf(List<String> accounts) {
        if (accounts.isEmpty()) {
            return Map.of();
        }
        try {
            return directory.findByAccounts(accounts).stream()
                    .collect(Collectors.toMap(EmployeeProfile::account, Function.identity(), (first, second) -> first));
        } catch (DirectoryUnavailableException e) {
            return Map.of();
        }
    }

    /**
     * {@code searchDirectory} for picking someone to put into a workspace: platform admins are left out, both those
     * already enrolled as such and initial platform admins who have not signed in yet (rule 1).
     */
    @Transactional(readOnly = true)
    public List<DirectoryEntry> searchDirectoryExcludingPlatformAdmins(String keyword) {
        return searchDirectory(keyword).stream().filter(employee -> !employee.platformAdmin()).toList();
    }

    /**
     * {@code lookupEmployees}: who these accounts are, in the order asked. Someone who never signed in has no user
     * record, only the directory's name and department; an initial platform admin counts as one before signing in.
     *
     * @throws EmployeeDirectoryUnavailableException when the directory cannot be reached; the caller's transaction
     *         is left intact, so it may carry on without the names
     */
    @Transactional(readOnly = true, noRollbackFor = EmployeeDirectoryUnavailableException.class)
    public List<LookedUpAccount> lookupEmployees(Collection<String> accounts) {
        Map<String, EmployeeProfile> employees;
        try {
            employees = directory.findByAccounts(accounts).stream()
                    .collect(Collectors.toMap(EmployeeProfile::account, Function.identity(), (a, b) -> a));
        } catch (DirectoryUnavailableException e) {
            throw new EmployeeDirectoryUnavailableException(e);
        }
        return accounts.stream().distinct().map(account -> {
            Optional<User> user = users.findByAccount(account);
            Optional<EmployeeProfile> employee = Optional.ofNullable(employees.get(account));
            return new LookedUpAccount(account, employee.isPresent(), isPlatformAdmin(account, user),
                    employee.map(EmployeeProfile::name).or(() -> user.map(User::name)).orElse(account),
                    employee.map(EmployeeProfile::department).or(() -> user.map(User::department)).orElse(null));
        }).toList();
    }

    /**
     * {@code getUserSummary}: for the admin console overview, the enrolled employees and those who signed in within the
     * last 7 days; the built-in admin account is in neither (rule 5).
     */
    @Transactional(readOnly = true)
    public UserCounts getUserSummary() {
        return new UserCounts(users.countEmployees(),
                users.countEmployeesSignedInSince(clock.instant().minus(RECENTLY_ACTIVE)));
    }

    /**
     * {@code getIdentitySettings}: the settings page's identity-source section (US-SET-01), straight from deployment
     * configuration; nothing here can be changed at runtime.
     */
    public IdentitySettings getIdentitySettings() {
        List<IdentitySettings.Adapter> available = identitySource.availableAdapters().stream()
                .map(adapter -> new IdentitySettings.Adapter(adapter.name(), adapter.implemented()))
                .toList();
        return new IdentitySettings(identitySource.activeAdapter(), available, builtInAdmin.enabled());
    }

    private boolean isPlatformAdmin(String account, Optional<User> user) {
        return user.map(known -> known.platformRole() == PlatformRole.PLATFORM_ADMIN)
                .orElseGet(() -> properties.initialPlatformAdmins().contains(account));
    }

    private SignInResult openSession(User user, Instant now) {
        SessionToken token = SessionToken.generate();
        try {
            user.openSession(token.sessionId(), now, properties.sessionTtl());
        } catch (UserDisabledException e) {
            return refuse(user.account(), SignInResult.Reason.DISABLED, now);
        }
        users.save(user);
        events.publishEvent(new SignedIn(user.account(), user.name(), user.builtIn(), now));
        return new SignInResult.SignedIn(token.value(),
                user.principalOf(token.sessionId(), now).orElseThrow());
    }

    private SignInResult refuse(String account, SignInResult.Reason reason, Instant now) {
        events.publishEvent(new SignInFailed(account, account == null ? null : nameOf(account), reason.name(), now));
        return new SignInResult.Refused(reason);
    }

    /** The person's name for the events audit records: enrolled, else as the directory knows them, else the account. */
    private String nameOf(String account) {
        return Optional.ofNullable(lookUpEmployees(List.of(account)).get(0).name()).orElse(account);
    }
}
