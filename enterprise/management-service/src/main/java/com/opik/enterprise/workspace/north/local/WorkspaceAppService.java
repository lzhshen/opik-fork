package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.pl.WorkspaceSummary;
import com.opik.enterprise.workspace.south.port.People;
import com.opik.enterprise.workspace.south.port.PeopleUnavailableException;
import com.opik.enterprise.workspace.south.port.Person;
import com.opik.enterprise.workspace.south.port.WorkspaceRepository;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The admin console's workspace use cases (US-WS-*). */
@Service
public class WorkspaceAppService {

    private final WorkspaceRepository workspaces;
    private final People people;

    WorkspaceAppService(WorkspaceRepository workspaces, People people) {
        this.workspaces = workspaces;
        this.people = people;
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
