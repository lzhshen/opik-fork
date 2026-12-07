package com.opik.enterprise.workspace.domain.workspace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** US-WS-01: creating a workspace, with or without a first manager (rule 2). US-MEM-02: adding members (rule 3). */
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

    private static final Instant JOINED = Instant.parse("2026-12-07T09:30:00Z");

    private static Workspace rdAgentPlatform(WorkspaceStatus status) {
        return Workspace.of("id-rd", WorkspaceName.of("rd-agent-platform"), status,
                Instant.parse("2026-11-03T09:00:00Z"), List.of(
                        new Membership("li.na", "manage", Instant.parse("2026-11-03T09:00:00Z")),
                        new Membership("wang.lei", "write", Instant.parse("2026-11-05T10:30:00Z")),
                        new Membership("liu.yang", "read", Instant.parse("2026-11-12T14:00:00Z"))));
    }

    @Test
    void usMem02Ac1AnEmployeeJoinsWithTheChosenRoleFromNow() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);

        List<Membership> added = rd.addMembers(List.of(new Candidate("gao.peng", true, false)), "write", JOINED);

        assertThat(added).containsExactly(new Membership("gao.peng", "write", JOINED));
        assertThat(rd.members()).hasSize(4).endsWith(new Membership("gao.peng", "write", JOINED));
        assertThat(rd.roleOf("gao.peng")).contains("write");
    }

    @Test
    void usMem02Ac2SeveralPeopleJoinTogetherSharingOneRole() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);

        List<Membership> added = rd.addMembers(List.of(new Candidate("he.fang", true, false),
                new Candidate("xu.li", true, false), new Candidate("he.fang", true, false)), "annotate", JOINED);

        assertThat(added).containsExactly(new Membership("he.fang", "annotate", JOINED),
                new Membership("xu.li", "annotate", JOINED));
        assertThat(rd.roleOf("he.fang")).contains("annotate");
        assertThat(rd.roleOf("xu.li")).contains("annotate");
        assertThat(rd.members()).hasSize(5);
    }

    @org.junit.jupiter.params.ParameterizedTest(name = "AC-4: a batch with {0} is refused as a whole")
    @org.junit.jupiter.params.provider.CsvSource({
            "wang.lei,  true,  false, MemberAlreadyInWorkspaceException",
            "zhang.wei, true,  true,  CandidateNotAdmissibleException",
            "ghost,     false, false, CandidateNotAdmissibleException"})
    void usMem02Ac4ABatchWithAMemberAPlatformAdminOrANonEmployeeIsRefusedAsAWhole(String account, boolean employee,
            boolean platformAdmin, String refusal) {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);
        List<Membership> before = rd.members();

        assertThatThrownBy(() -> rd.addMembers(List.of(new Candidate("gao.peng", true, false),
                new Candidate(account, employee, platformAdmin)), "write", JOINED))
                .satisfies(thrown -> assertThat(thrown.getClass().getSimpleName()).isEqualTo(refusal));
        assertThat(rd.members()).isEqualTo(before);
        assertThat(rd.roleOf("gao.peng")).isEmpty();
    }

    @Test
    void usMem02Ac6NobodyToAddIsRefused() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);

        assertThatThrownBy(() -> rd.addMembers(List.of(), "write", JOINED))
                .isInstanceOf(NoOneToAddException.class);
        assertThat(rd.members()).hasSize(3);
    }

    @Test
    void usMem02NobodyCanBeAddedToAnArchivedWorkspace() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ARCHIVED);

        assertThatThrownBy(() -> rd.addMembers(List.of(new Candidate("gao.peng", true, false)), "write", JOINED))
                .isInstanceOf(WorkspaceArchivedException.class);
        assertThat(rd.members()).hasSize(3);
    }
}
