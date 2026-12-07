package com.opik.enterprise.workspace.domain.workspace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** US-WS-01: creating a workspace, with or without a first manager; US-WS-02: appointing a manager (rule 2). */
class WorkspaceTest {

    private static final Instant NOW = Instant.parse("2026-12-07T08:00:00Z");

    @Test
    void ac3TheFirstManagerJoinsAsManage() {
        Workspace created = Workspace.create("id-1", WorkspaceName.of("rd-search-team"),
                Optional.of(new Candidate("zhao.min", true, false)), NOW);

        assertThat(created.isUsable()).isTrue();
        assertThat(created.managers()).containsExactly("zhao.min");
        assertThat(created.roleOf("zhao.min")).contains("manage");
        assertThat(created.members()).hasSize(1);
        assertThat(created.createdAt()).isEqualTo(NOW);
    }

    @Test
    void ac4AWorkspaceCanBeCreatedWithoutAnyManager() {
        Workspace created = Workspace.create("id-1", WorkspaceName.of("rd-search-team"), Optional.empty(), NOW);

        assertThat(created.isUsable()).isTrue();
        assertThat(created.managers()).isEmpty();
        assertThat(created.members()).isEmpty();
    }

    @org.junit.jupiter.params.ParameterizedTest(name = "AC-6: {0} cannot be the first manager")
    @org.junit.jupiter.params.provider.CsvSource({
            "zhang.wei, true,  true",
            "ghost,     false, false"})
    void aPlatformAdminOrSomeoneOutsideTheDirectoryCannotBeTheFirstManager(String account, boolean employee,
            boolean platformAdmin) {
        Candidate candidate = new Candidate(account, employee, platformAdmin);

        assertThat(candidate.admissible()).isFalse();
        assertThatThrownBy(() -> Workspace.create("id-1", WorkspaceName.of("rd-search-team"), Optional.of(candidate),
                NOW)).isInstanceOf(CandidateNotAdmissibleException.class);
    }

    @Test
    void anEmployeeWhoIsNotAPlatformAdminIsAdmissible() {
        assertThat(new Candidate("zhao.min", true, false).admissible()).isTrue();
    }

    private static final Instant JOINED = Instant.parse("2026-11-03T09:00:00Z");

    @Test
    void wsAppointAc1SomeoneWhoIsNotAMemberJoinsAsManage() {
        Workspace searchTeam = Workspace.create("id-2", WorkspaceName.of("rd-search-team"), Optional.empty(), JOINED);

        Workspace appointed = searchTeam.assignManager(new Candidate("gao.peng", true, false), NOW);

        assertThat(appointed.managers()).containsExactly("gao.peng");
        assertThat(appointed.members()).containsExactly(new Membership("gao.peng", "manage", NOW));
        assertThat(searchTeam.members()).isEmpty();
    }

    @Test
    void wsAppointAc2AMemberWithAnotherRoleIsChangedToManageAndKeepsWhenSheJoined() {
        Workspace appointed = agentPlatform().assignManager(new Candidate("wang.lei", true, false), NOW);

        assertThat(appointed.managers()).containsExactly("li.na", "wang.lei");
        assertThat(appointed.members()).containsExactly(
                new Membership("li.na", "manage", JOINED),
                new Membership("wang.lei", "manage", JOINED),
                new Membership("liu.yang", "read", JOINED));
    }

    @org.junit.jupiter.params.ParameterizedTest(name = "AC-4: {0} cannot be appointed manager")
    @org.junit.jupiter.params.provider.CsvSource({
            "zhang.wei, true,  true",
            "ghost,     false, false"})
    void wsAppointAc4APlatformAdminOrSomeoneOutsideTheDirectoryCannotBeAppointed(String account, boolean employee,
            boolean platformAdmin) {
        Workspace agentPlatform = agentPlatform();

        assertThatThrownBy(() -> agentPlatform.assignManager(new Candidate(account, employee, platformAdmin), NOW))
                .isInstanceOf(CandidateNotAdmissibleException.class);
        assertThat(agentPlatform.managers()).containsExactly("li.na");
    }

    @Test
    void wsAppointAc4SomeoneWhoIsAlreadyAManagerCannotBeAppointedAgain() {
        Workspace agentPlatform = agentPlatform();

        assertThatThrownBy(() -> agentPlatform.assignManager(new Candidate("li.na", true, false), NOW))
                .isInstanceOf(AlreadyManagerException.class);
        assertThat(agentPlatform.members()).hasSize(3);
    }

    @Test
    void wsAppointNoManagerCanBeAppointedInAnArchivedWorkspace() {
        Workspace archived = Workspace.of("id-1", WorkspaceName.of("rd-agent-platform"), WorkspaceStatus.ARCHIVED,
                JOINED, agentPlatform().members());

        assertThatThrownBy(() -> archived.assignManager(new Candidate("gao.peng", true, false), NOW))
                .isInstanceOf(WorkspaceArchivedException.class);
        assertThat(archived.managers()).containsExactly("li.na");
    }

    /** rd-agent-platform as fixtures.md has it: 李娜 Manage, 王磊 Write, 刘洋 Read. */
    private static Workspace agentPlatform() {
        return Workspace.of("id-1", WorkspaceName.of("rd-agent-platform"), WorkspaceStatus.ACTIVE, JOINED, List.of(
                new Membership("li.na", "manage", JOINED),
                new Membership("wang.lei", "write", JOINED),
                new Membership("liu.yang", "read", JOINED)));
    }
}
