package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.workspace.Candidate;
import com.opik.enterprise.workspace.domain.workspace.Membership;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceName;
import com.opik.enterprise.workspace.pl.ManagerAssigned;
import com.opik.enterprise.workspace.pl.WorkspaceCreated;
import com.opik.enterprise.workspace.pl.WorkspaceSummary;
import com.opik.enterprise.workspace.south.port.People;
import com.opik.enterprise.workspace.south.port.PeopleUnavailableException;
import com.opik.enterprise.workspace.south.port.Person;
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

/** The admin console's workspace use cases (US-WS-*). */
@Service
public class WorkspaceAppService {

    private final WorkspaceRepository workspaces;
    private final People people;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    WorkspaceAppService(WorkspaceRepository workspaces, People people, ApplicationEventPublisher events,
            Clock clock) {
        this.workspaces = workspaces;
        this.people = people;
        this.events = events;
        this.clock = clock;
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
        return all.stream().map(workspace -> summaryOf(workspace, names)).toList();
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
                firstManager.map(Person::account).orElse(null), operatorAccount, now));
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
                previousRole.orElse(null), operatorAccount, now));
        return summaryOf(appointed, namesOf(appointed.managers()));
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
        return new WorkspaceSummary(workspace.name().value(), workspace.status().name(),
                workspace.managers().stream()
                        .map(account -> new WorkspaceSummary.Manager(account, names.getOrDefault(account, account)))
                        .toList(),
                workspace.members().size(), 0, workspace.createdAt());
    }
}
