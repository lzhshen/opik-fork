package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.Requirement;
import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.domain.serviceaccount.IssuedKey;
import com.opik.enterprise.workspace.domain.serviceaccount.RevokedKey;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccount;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRole;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.pl.ApiKeyIssued;
import com.opik.enterprise.workspace.pl.ApiKeyItem;
import com.opik.enterprise.workspace.pl.ApiKeyRevoked;
import com.opik.enterprise.workspace.pl.IssuedApiKey;
import com.opik.enterprise.workspace.pl.NewServiceAccount;
import com.opik.enterprise.workspace.pl.ServiceAccountApproved;
import com.opik.enterprise.workspace.pl.ServiceAccountCounts;
import com.opik.enterprise.workspace.pl.ServiceAccountCreated;
import com.opik.enterprise.workspace.pl.ServiceAccountDeleted;
import com.opik.enterprise.workspace.pl.ServiceAccountItem;
import com.opik.enterprise.workspace.pl.ServiceAccountRejected;
import com.opik.enterprise.workspace.pl.ServiceAccountRequested;
import com.opik.enterprise.workspace.pl.ServiceAccountWithdrawn;
import com.opik.enterprise.workspace.south.port.ServiceAccountNameTakenException;
import com.opik.enterprise.workspace.south.port.ServiceAccountNotFoundException;
import com.opik.enterprise.workspace.south.port.ServiceAccountRepository;
import com.opik.enterprise.workspace.south.port.WorkspaceRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service accounts and their keys (US-SA-01, US-SA-03, US-SA-05): in a workspace, listing, applying or creating,
 * withdrawing, deleting, and issuing, listing and revoking keys, only for whoever holds {@code service_account_manage} there; across
 * workspaces, the admin console's list, review and deletion.
 */
@Service
public class ServiceAccountAppService {

    private static final Requirement MANAGE_SERVICE_ACCOUNTS =
            Requirement.permissions(Set.of(Permission.SERVICE_ACCOUNT_MANAGE));

    private final WorkspaceGate gate;
    private final ServiceAccountRepository serviceAccounts;
    private final WorkspaceRepository workspaces;
    private final WorkspaceListings listings;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final DisplayNames names;

    ServiceAccountAppService(WorkspaceGate gate, ServiceAccountRepository serviceAccounts,
            WorkspaceRepository workspaces, WorkspaceListings listings, ApplicationEventPublisher events, Clock clock,
            DisplayNames names) {
        this.gate = gate;
        this.serviceAccounts = serviceAccounts;
        this.workspaces = workspaces;
        this.listings = listings;
        this.events = events;
        this.clock = clock;
        this.names = names;
    }

    /** {@code listServiceAccounts}: the workspace's service accounts, oldest first. */
    @Transactional(readOnly = true)
    public Guarded<List<ServiceAccountItem>> listServiceAccounts(String sessionToken, String workspaceName) {
        return gate.inWorkspace(sessionToken, workspaceName, MANAGE_SERVICE_ACCOUNTS,
                (subject, workspace) -> itemsOf(serviceAccounts.findByWorkspace(workspace.id()),
                        Map.of(workspace.id(), workspace)));
    }

    /**
     * Adds a service account to the workspace, depending on who asks. A workspace manager's is
     * {@code applyServiceAccount}: it waits for a platform admin, with no key, and {@link ServiceAccountRequested} is
     * published. A platform admin's is {@code createServiceAccount}: it is in effect at once with its first key,
     * whose secret is answered this once, and {@link ServiceAccountCreated} and {@link ApiKeyIssued} are published.
     * Either way in the same transaction; nothing in the request can skip the approval.
     *
     * @throws com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRuleViolation when a rule of
     *         rules.md §4 refuses it
     * @throws ServiceAccountNameTakenException when the workspace already has a service account with this name
     */
    @Transactional
    public Guarded<NewServiceAccount> addServiceAccount(String sessionToken, String workspaceName, String name,
            String role, String purpose) {
        return gate.inWorkspace(sessionToken, workspaceName, MANAGE_SERVICE_ACCOUNTS, (subject, workspace) -> {
            Instant now = clock.instant();
            String id = UUID.randomUUID().toString();
            ServiceAccountRole asked = ServiceAccountRole.of(role);
            if (!subject.countsAsManager()) {
                ServiceAccount applied = ServiceAccount.apply(id, workspace.id(), workspace.isUsable(), name, asked,
                        purpose, subject.account(), now);
                store(applied);
                events.publishEvent(new ServiceAccountRequested(applied.id(), applied.name(), workspace.id(),
                        workspace.name().value(), applied.role().roleName(), applied.purpose(), subject.account(),
                        names.ofPerson(subject.account()), now));
                return new NewServiceAccount(itemOf(applied, workspace), null);
            }
            IssuedKey created = ServiceAccount.createActive(id, workspace.id(), workspace.isUsable(), name, asked,
                    purpose, subject.account(), now, UUID.randomUUID().toString());
            ServiceAccount account = created.serviceAccount();
            store(account);
            String operatorName = names.ofPerson(subject.account());
            events.publishEvent(new ServiceAccountCreated(account.id(), account.name(), workspace.id(),
                    workspace.name().value(), account.role().roleName(), account.purpose(), subject.account(),
                    operatorName, now));
            events.publishEvent(new ApiKeyIssued(created.key().id(), created.key().prefix(), account.id(),
                    account.name(), workspace.id(), workspace.name().value(), subject.account(), operatorName, now));
            return new NewServiceAccount(itemOf(account, workspace), new IssuedApiKey(created.key().id(),
                    created.key().prefix(), created.secret(), created.key().createdAt()));
        });
    }

    private void store(ServiceAccount added) {
        if (serviceAccounts.nameTaken(added.workspaceId(), added.name())) {
            throw new ServiceAccountNameTakenException(added.name(), null);
        }
        serviceAccounts.add(added);
    }

    private ServiceAccountItem itemOf(ServiceAccount account, Workspace workspace) {
        return itemsOf(List.of(account), Map.of(workspace.id(), workspace)).get(0);
    }

    /**
     * {@code withdrawApplication}: an application still waiting for approval is deleted, keys and all, and
     * {@link ServiceAccountWithdrawn} is published in the same transaction. Any manager of the workspace may withdraw
     * (design §3.2.2, provisional).
     *
     * @throws ServiceAccountNotFoundException when the workspace has no service account with this id
     * @throws com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRuleViolation when it is already in
     *         effect
     */
    @Transactional
    public Guarded<Void> withdrawApplication(String sessionToken, String workspaceName, String serviceAccountId) {
        return gate.inWorkspace(sessionToken, workspaceName, MANAGE_SERVICE_ACCOUNTS, (subject, workspace) -> {
            ServiceAccount application = serviceAccounts.findInWorkspace(workspace.id(), serviceAccountId)
                    .orElseThrow(() -> new ServiceAccountNotFoundException(serviceAccountId));
            application.withdraw();
            serviceAccounts.remove(application);
            events.publishEvent(new ServiceAccountWithdrawn(application.id(), application.name(), workspace.id(),
                    workspace.name().value(), subject.account(), names.ofPerson(subject.account()),
                    clock.instant()));
            return null;
        });
    }

    /**
     * {@code deleteServiceAccount} from access management: a service account in effect is deleted with all its keys,
     * so none of them is good for Opik's next callback, and {@link ServiceAccountDeleted} is published in the same
     * transaction. Nothing it wrote into Opik is touched.
     *
     * @throws ServiceAccountNotFoundException when the workspace has no service account with this id
     * @throws com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRuleViolation while it waits for
     *         approval (it is withdrawn instead)
     */
    @Transactional
    public Guarded<Void> deleteServiceAccount(String sessionToken, String workspaceName, String serviceAccountId) {
        return gate.inWorkspace(sessionToken, workspaceName, MANAGE_SERVICE_ACCOUNTS, (subject, workspace) -> {
            ServiceAccount serviceAccount = serviceAccounts.findInWorkspace(workspace.id(), serviceAccountId)
                    .orElseThrow(() -> new ServiceAccountNotFoundException(serviceAccountId));
            delete(serviceAccount, workspace, subject.account());
            return null;
        });
    }

    /**
     * {@code deleteServiceAccount} from the admin console: the same, for a service account of any workspace. Who may
     * call it is decided at the entry point.
     *
     * @throws ServiceAccountNotFoundException when there is no such service account
     * @throws com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRuleViolation while it waits for
     *         approval
     */
    @Transactional
    public void deleteAnyServiceAccount(String operatorAccount, String serviceAccountId) {
        ServiceAccount serviceAccount = serviceAccounts.findById(serviceAccountId)
                .orElseThrow(() -> new ServiceAccountNotFoundException(serviceAccountId));
        delete(serviceAccount, workspaceOf(serviceAccount), operatorAccount);
    }

    private void delete(ServiceAccount serviceAccount, Workspace workspace, String operatorAccount) {
        serviceAccount.delete();
        serviceAccounts.remove(serviceAccount);
        events.publishEvent(new ServiceAccountDeleted(serviceAccount.id(), serviceAccount.name(), workspace.id(),
                workspace.name().value(), operatorAccount, names.ofPerson(operatorAccount), clock.instant()));
    }

    /** {@code listApiKeys}: the service account's keys, oldest first, by prefix only. */
    @Transactional(readOnly = true)
    public Guarded<List<ApiKeyItem>> listApiKeys(String sessionToken, String workspaceName, String serviceAccountId) {
        return gate.inWorkspace(sessionToken, workspaceName, MANAGE_SERVICE_ACCOUNTS, (subject, workspace) ->
                serviceAccounts.findInWorkspace(workspace.id(), serviceAccountId)
                        .orElseThrow(() -> new ServiceAccountNotFoundException(serviceAccountId))
                        .keys().stream()
                        .map(key -> new ApiKeyItem(key.id(), key.prefix(), key.createdAt(), key.lastUsedAt()))
                        .toList());
    }

    /**
     * {@code issueApiKey}: a new key for a service account in effect, answered with its full secret this once; only
     * its prefix and digest are kept and {@link ApiKeyIssued} is published in the same transaction.
     *
     * @throws ServiceAccountNotFoundException when the workspace has no service account with this id
     * @throws com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRuleViolation while it waits for
     *         approval
     */
    @Transactional
    public Guarded<IssuedApiKey> issueApiKey(String sessionToken, String workspaceName, String serviceAccountId) {
        return gate.inWorkspace(sessionToken, workspaceName, MANAGE_SERVICE_ACCOUNTS, (subject, workspace) -> {
            ServiceAccount serviceAccount = serviceAccounts.findInWorkspace(workspace.id(), serviceAccountId)
                    .orElseThrow(() -> new ServiceAccountNotFoundException(serviceAccountId));
            IssuedKey issued = serviceAccount.issueKey(workspace.isUsable(), UUID.randomUUID().toString(),
                    clock.instant());
            serviceAccounts.addKey(issued.serviceAccount(), issued.key());
            events.publishEvent(new ApiKeyIssued(issued.key().id(), issued.key().prefix(), serviceAccount.id(),
                    serviceAccount.name(), workspace.id(), workspace.name().value(), subject.account(),
                    names.ofPerson(subject.account()), issued.key().createdAt()));
            return new IssuedApiKey(issued.key().id(), issued.key().prefix(), issued.secret(),
                    issued.key().createdAt());
        });
    }

    /**
     * {@code revokeApiKey}: one key of the service account is deleted and {@link ApiKeyRevoked} is published in the
     * same transaction.
     *
     * @throws ServiceAccountNotFoundException when the workspace has no service account with this id
     * @throws com.opik.enterprise.workspace.domain.serviceaccount.ApiKeyNotFoundException when the service account
     *         has no key with this id
     */
    @Transactional
    public Guarded<Void> revokeApiKey(String sessionToken, String workspaceName, String serviceAccountId,
            String keyId) {
        return gate.inWorkspace(sessionToken, workspaceName, MANAGE_SERVICE_ACCOUNTS, (subject, workspace) -> {
            ServiceAccount serviceAccount = serviceAccounts.findInWorkspace(workspace.id(), serviceAccountId)
                    .orElseThrow(() -> new ServiceAccountNotFoundException(serviceAccountId));
            RevokedKey revoked = serviceAccount.revokeKey(keyId);
            serviceAccounts.removeKey(revoked.serviceAccount(), revoked.key());
            events.publishEvent(new ApiKeyRevoked(revoked.key().id(), revoked.key().prefix(), serviceAccount.id(),
                    serviceAccount.name(), workspace.id(), workspace.name().value(), subject.account(),
                    names.ofPerson(subject.account()), clock.instant()));
            return null;
        });
    }

    /**
     * {@code approveApplication}: a platform admin lets an application waiting for approval take effect, still with
     * no key; {@link ServiceAccountApproved} carries the comment (null or blank when none) and is published in the
     * same transaction. Who may call it is decided at the entry point.
     *
     * @throws ServiceAccountNotFoundException when there is no such application (withdrawn meanwhile)
     * @throws com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRuleViolation when it is already in
     *         effect or its workspace is archived
     */
    @Transactional
    public ServiceAccountItem approveApplication(String operatorAccount, String serviceAccountId, String comment) {
        ServiceAccount application = serviceAccounts.findById(serviceAccountId)
                .orElseThrow(() -> new ServiceAccountNotFoundException(serviceAccountId));
        Workspace workspace = workspaceOf(application);
        ServiceAccount approved = application.approve(workspace.isUsable(), comment);
        serviceAccounts.saveStatus(approved);
        events.publishEvent(new ServiceAccountApproved(approved.id(), approved.name(), workspace.id(),
                workspace.name().value(), approved.role().roleName(), approved.requestedBy(), comment,
                operatorAccount, names.ofPerson(operatorAccount), clock.instant()));
        return itemsOf(List.of(approved), Map.of(workspace.id(), workspace)).get(0);
    }

    /**
     * {@code rejectApplication}: a platform admin turns down an application waiting for approval; it is deleted (the
     * record is not kept, open question Q3) and {@link ServiceAccountRejected}, carrying the comment, is published in
     * the same transaction. Who may call it is decided at the entry point.
     *
     * @throws ServiceAccountNotFoundException when there is no such application (withdrawn meanwhile)
     * @throws com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRuleViolation when it is already in
     *         effect
     */
    @Transactional
    public void rejectApplication(String operatorAccount, String serviceAccountId, String comment) {
        ServiceAccount application = serviceAccounts.findById(serviceAccountId)
                .orElseThrow(() -> new ServiceAccountNotFoundException(serviceAccountId));
        Workspace workspace = workspaceOf(application);
        application.reject(comment);
        serviceAccounts.remove(application);
        events.publishEvent(new ServiceAccountRejected(application.id(), application.name(), workspace.id(),
                workspace.name().value(), application.role().roleName(), application.requestedBy(), comment,
                operatorAccount, names.ofPerson(operatorAccount), clock.instant()));
    }

    private Workspace workspaceOf(ServiceAccount serviceAccount) {
        return workspaces.findById(serviceAccount.workspaceId()).orElseThrow(
                () -> new IllegalStateException("Service account without a workspace: " + serviceAccount.id()));
    }

    /** {@code listServiceAccounts} for the admin console: every workspace's, those waiting for approval first. */
    @Transactional(readOnly = true)
    public List<ServiceAccountItem> listAllServiceAccounts() {
        Map<String, Workspace> workspacesById = workspaces.findAll().stream()
                .collect(Collectors.toMap(Workspace::id, workspace -> workspace));
        return itemsOf(serviceAccounts.findAll(), workspacesById);
    }

    /**
     * {@code getServiceAccountSummary} for the admin console overview: those in effect in a workspace still in use, and
     * the requests waiting for approval (rule 4).
     */
    @Transactional(readOnly = true)
    public ServiceAccountCounts getServiceAccountSummary() {
        return new ServiceAccountCounts(serviceAccounts.countActiveInUsableWorkspaces(),
                serviceAccounts.countPendingApproval());
    }

    private List<ServiceAccountItem> itemsOf(List<ServiceAccount> accounts, Map<String, Workspace> workspacesById) {
        return listings.serviceAccounts(accounts, workspacesById);
    }
}
