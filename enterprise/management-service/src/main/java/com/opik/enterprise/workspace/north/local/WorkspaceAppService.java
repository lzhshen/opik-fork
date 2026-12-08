package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccount;
import com.opik.enterprise.workspace.domain.workspace.Candidate;
import com.opik.enterprise.workspace.domain.workspace.Membership;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceName;
import com.opik.enterprise.workspace.pl.ManagerAssigned;
import com.opik.enterprise.workspace.pl.ManagerRevoked;
import com.opik.enterprise.workspace.pl.ServiceAccountItem;
import com.opik.enterprise.workspace.pl.WorkspaceCounts;
import com.opik.enterprise.workspace.pl.WorkspaceArchived;
import com.opik.enterprise.workspace.pl.WorkspaceCreated;
import com.opik.enterprise.workspace.pl.WorkspaceDetail;
import com.opik.enterprise.workspace.pl.WorkspaceMember;
import com.opik.enterprise.workspace.pl.WorkspaceRestored;
import com.opik.enterprise.workspace.pl.WorkspaceSummary;
import com.opik.enterprise.workspace.south.port.People;
import com.opik.enterprise.workspace.south.port.PeopleUnavailableException;
import com.opik.enterprise.workspace.south.port.Person;
import com.opik.enterprise.workspace.south.port.ServiceAccountRepository;
import com.opik.enterprise.workspace.south.port.WorkspaceNameTakenException;
import com.opik.enterprise.workspace.south.port.WorkspaceRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** The admin console's workspace use cases (US-WS-*). */
@Service
public class WorkspaceAppService {

    /**
     * Archiving runs one at a time, from loading the workspace to committing, so two platform admins archiving the
     * last two workspaces in use at the same moment cannot leave none (single-instance deployment).
     */
    private final Object archiving = new Object();

    private final WorkspaceRepository workspaces;
    private final ServiceAccountRepository serviceAccounts;
    private final WorkspaceListings listings;
    private final People people;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final TransactionTemplate transactions;
    private final DisplayNames names;

    WorkspaceAppService(WorkspaceRepository workspaces, ServiceAccountRepository serviceAccounts,
            WorkspaceListings listings, People people, ApplicationEventPublisher events, Clock clock,
            TransactionTemplate transactions, DisplayNames names) {
        this.workspaces = workspaces;
        this.serviceAccounts = serviceAccounts;
        this.listings = listings;
        this.people = people;
        this.events = events;
        this.clock = clock;
        this.transactions = transactions;
        this.names = names;
    }

    /**
     * {@code listWorkspaces}: every workspace, archived ones last. Managers are shown by name; while the directory
     * cannot be reached they are shown by account rather than failing the whole list.
     */
    @Transactional(readOnly = true)
    public List<WorkspaceSummary> listWorkspaces() {
        List<Workspace> all = workspaces.findAll();
        Map<String, String> names = namesOf(all.stream().flatMap(workspace -> workspace.managers().stream())
                .distinct().toList());
        Map<String, Long> serviceAccountCounts = serviceAccounts.findAll().stream()
                .collect(Collectors.groupingBy(ServiceAccount::workspaceId, Collectors.counting()));
        return all.stream().map(workspace -> summaryOf(workspace, names,
                serviceAccountCounts.getOrDefault(workspace.id(), 0L).intValue())).toList();
    }

    /**
     * {@code getWorkspace}: one workspace, archived or not, with its managers, every member and every service
     * account. Members are described like the member list.
     *
     * @throws WorkspaceNotFoundException when there is no workspace with the name
     */
    @Transactional(readOnly = true)
    public WorkspaceDetail getWorkspace(String workspaceName) {
        return detailOf(workspaces.findByName(workspaceName)
                .orElseThrow(() -> new WorkspaceNotFoundException(workspaceName)));
    }

    private WorkspaceDetail detailOf(Workspace workspace) {
        List<WorkspaceMember> members = listings.members(workspace.members());
        List<ServiceAccountItem> accounts = listings.serviceAccounts(serviceAccounts.findByWorkspace(workspace.id()),
                Map.of(workspace.id(), workspace));
        return new WorkspaceDetail(workspace.name().value(), workspace.status().name(), workspace.createdAt(),
                workspace.archivedAt().orElse(null), members.size(), accounts.size(),
                members.stream().filter(member -> workspace.managers().contains(member.account())).toList(),
                members, accounts);
    }

    /**
     * {@code getWorkspaceSummary}: for the admin console overview, the workspaces in use and archived, and those in use
     * without a manager, oldest first. An archived workspace never needs a manager (rule 2).
     */
    @Transactional(readOnly = true)
    public WorkspaceCounts getWorkspaceSummary() {
        List<Workspace> all = workspaces.findAll();
        List<Workspace> usable = all.stream().filter(Workspace::isUsable).toList();
        return new WorkspaceCounts(usable.size(), all.size() - usable.size(),
                usable.stream().filter(workspace -> workspace.managers().isEmpty())
                        .map(workspace -> workspace.name().value()).toList());
    }

    /**
     * {@code countWorkspacesOf}: in how many workspaces each of these accounts is a member, for the user list.
     * Archived workspaces do not count (rule 2); someone in none counts 0.
     */
    @Transactional(readOnly = true)
    public Map<String, Integer> countWorkspacesOf(Collection<String> accounts) {
        Set<String> distinct = new LinkedHashSet<>(accounts);
        Map<String, Integer> counted = workspaces.countUsableWorkspacesOf(distinct);
        return distinct.stream().collect(Collectors.toMap(Function.identity(),
                account -> counted.getOrDefault(account, 0), (first, second) -> first, LinkedHashMap::new));
    }

    /**
     * {@code createWorkspace}: a platform admin creates a workspace, optionally naming its first manager, who can
     * enter it as Manage from their next sign-in. {@link WorkspaceCreated} is published in the same transaction.
     *
     * @throws com.opik.enterprise.workspace.domain.workspace.InvalidWorkspaceNameException when the name breaks
     *         the naming rule
     * @throws WorkspaceNameTakenException when any workspace, archived ones included, already has the name
     */
    @Transactional
    public WorkspaceSummary createWorkspace(String operatorAccount, String name, String firstManagerAccount) {
        Instant now = clock.instant();
        WorkspaceName workspaceName = WorkspaceName.of(name);
        if (workspaces.findByName(workspaceName.value()).isPresent()) {
            throw new WorkspaceNameTakenException(workspaceName.value(), null);
        }
        Optional<Person> firstManager = Optional.ofNullable(firstManagerAccount)
                .filter(account -> !account.isBlank())
                .map(account -> people.lookup(List.of(account)).get(0));
        Workspace workspace = Workspace.create(UUID.randomUUID().toString(), workspaceName,
                firstManager.map(person -> new Candidate(person.account(), person.employee(), person.platformAdmin())),
                now);
        workspaces.add(workspace);
        events.publishEvent(new WorkspaceCreated(workspace.id(), workspace.name().value(),
                firstManager.map(Person::account).orElse(null), firstManager.map(Person::name).orElse(null),
                operatorAccount, names.ofPerson(operatorAccount), now));
        return summaryOf(workspace, firstManager.map(person -> Map.of(person.account(), person.name()))
                .orElse(Map.of()));
    }

    /**
     * {@code assignManager}: a platform admin appoints a manager. Someone who is not a member joins as Manage; a
     * member holding another role is changed to Manage. Takes effect on the person's next request, no sign-in needed.
     * {@link ManagerAssigned} is published in the same transaction.
     *
     * @throws WorkspaceNotFoundException when there is no workspace with the name
     * @throws com.opik.enterprise.workspace.domain.workspace.WorkspaceArchivedException when it is archived
     * @throws com.opik.enterprise.workspace.domain.workspace.CandidateNotAdmissibleException when the person is not an
     *         employee or is a platform admin
     * @throws com.opik.enterprise.workspace.domain.workspace.AlreadyManagerException when they already manage it
     * @throws PeopleUnavailableException when the employee directory cannot be reached; nothing changes
     */
    @Transactional
    public WorkspaceSummary assignManager(String operatorAccount, String workspaceName, String candidateAccount) {
        Instant now = clock.instant();
        Workspace workspace = workspaces.findByName(workspaceName)
                .orElseThrow(() -> new WorkspaceNotFoundException(workspaceName));
        Person person = people.lookup(List.of(candidateAccount)).get(0);
        Optional<String> previousRole = workspace.roleOf(person.account());
        Workspace appointed = workspace.assignManager(
                new Candidate(person.account(), person.employee(), person.platformAdmin()), now);
        Membership manager = appointed.members().stream()
                .filter(member -> member.account().equals(person.account()))
                .findFirst().orElseThrow();
        workspaces.saveMember(appointed.id(), manager);
        events.publishEvent(new ManagerAssigned(appointed.id(), appointed.name().value(), person.account(),
                person.name(), previousRole.orElse(null), names.ofRole(previousRole.orElse(null)), operatorAccount,
                names.ofPerson(operatorAccount), now));
        return summaryOf(appointed, namesOf(appointed.managers()));
    }

    /**
     * {@code revokeManager}: a platform admin takes Manage away from a manager, who stays a member with Write and keeps
     * when they joined; the last manager may be revoked too (rule 2). Effective on the person's next request.
     * {@link ManagerRevoked} is published in the same transaction. Returns the workspace as its detail shows it now.
     *
     * @throws WorkspaceNotFoundException when there is no workspace with the name
     * @throws com.opik.enterprise.workspace.domain.workspace.WorkspaceArchivedException when it is archived
     * @throws com.opik.enterprise.workspace.domain.workspace.NotAManagerException when the account does not manage it
     */
    @Transactional
    public WorkspaceDetail revokeManager(String operatorAccount, String workspaceName, String account) {
        Workspace workspace = workspaces.findByName(workspaceName)
                .orElseThrow(() -> new WorkspaceNotFoundException(workspaceName));
        workspaces.saveMember(workspace.id(), workspace.revokeManager(account));
        events.publishEvent(new ManagerRevoked(workspace.id(), workspace.name().value(), account,
                names.ofPerson(account), operatorAccount, names.ofPerson(operatorAccount), clock.instant()));
        return detailOf(workspace);
    }

    /**
     * {@code archiveWorkspace} (rule 2): members can no longer enter it and its service account keys stop working at
     * once; members, service accounts and data are kept. {@link WorkspaceArchived} is published in the same
     * transaction. Returns the workspace as its detail shows it now.
     *
     * @throws WorkspaceNotFoundException when there is no workspace with the name
     * @throws com.opik.enterprise.workspace.domain.workspace.WorkspaceArchivedException when it is already archived
     * @throws com.opik.enterprise.workspace.domain.workspace.LastActiveWorkspaceException when it is the last one in
     *         use
     */
    public WorkspaceDetail archiveWorkspace(String operatorAccount, String workspaceName) {
        synchronized (archiving) {
            return transactions.execute(status -> {
                Instant now = clock.instant();
                Workspace workspace = workspaces.findByName(workspaceName)
                        .orElseThrow(() -> new WorkspaceNotFoundException(workspaceName));
                Workspace archived = workspace.archive(workspaces.countOtherUsable(workspace.id()), now);
                workspaces.saveStatus(archived);
                events.publishEvent(new WorkspaceArchived(archived.id(), archived.name().value(), operatorAccount,
                        names.ofPerson(operatorAccount), now));
                return detailOf(archived);
            });
        }
    }

    /**
     * {@code restoreWorkspace} (rule 2): the workspace is in use again with the members, roles, service accounts and
     * keys it had. {@link WorkspaceRestored} is published in the same transaction. Returns the workspace as its detail
     * shows it now.
     *
     * @throws WorkspaceNotFoundException when there is no workspace with the name
     * @throws com.opik.enterprise.workspace.domain.workspace.WorkspaceNotArchivedException when it is not archived
     */
    @Transactional
    public WorkspaceDetail restoreWorkspace(String operatorAccount, String workspaceName) {
        Workspace restored = workspaces.findByName(workspaceName)
                .orElseThrow(() -> new WorkspaceNotFoundException(workspaceName))
                .restore();
        workspaces.saveStatus(restored);
        events.publishEvent(new WorkspaceRestored(restored.id(), restored.name().value(), operatorAccount,
                names.ofPerson(operatorAccount), clock.instant()));
        return detailOf(restored);
    }

    private Map<String, String> namesOf(List<String> accounts) {
        if (accounts.isEmpty()) {
            return Map.of();
        }
        try {
            return people.lookup(accounts).stream()
                    .collect(Collectors.toMap(Person::account, Person::name, (a, b) -> a));
        } catch (PeopleUnavailableException e) {
            return accounts.stream().collect(Collectors.toMap(Function.identity(), Function.identity()));
        }
    }

    private static WorkspaceSummary summaryOf(Workspace workspace, Map<String, String> names) {
        return summaryOf(workspace, names, 0);
    }

    private static WorkspaceSummary summaryOf(Workspace workspace, Map<String, String> names,
            int serviceAccountCount) {
        return new WorkspaceSummary(workspace.name().value(), workspace.status().name(),
                workspace.managers().stream()
                        .map(account -> new WorkspaceSummary.Manager(account, names.getOrDefault(account, account)))
                        .toList(),
                workspace.members().size(), serviceAccountCount, workspace.createdAt(),
                workspace.archivedAt().orElse(null));
    }
}
