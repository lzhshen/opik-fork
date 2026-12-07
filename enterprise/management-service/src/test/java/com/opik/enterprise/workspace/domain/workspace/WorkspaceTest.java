package com.opik.enterprise.workspace.domain.workspace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** US-WS-01: creating a workspace, with or without a first manager; US-WS-02: appointing a manager (rule 2); US-MEM-02: adding members (rule 3);
 * US-WS-03: revoking a manager. */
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

    private static final Instant ADDED_AT = Instant.parse("2026-12-07T09:30:00Z");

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

        List<Membership> added = rd.addMembers(List.of(new Candidate("gao.peng", true, false)), "write", ADDED_AT);

        assertThat(added).containsExactly(new Membership("gao.peng", "write", ADDED_AT));
        assertThat(rd.members()).hasSize(4).endsWith(new Membership("gao.peng", "write", ADDED_AT));
        assertThat(rd.roleOf("gao.peng")).contains("write");
    }

    @Test
    void usMem02Ac2SeveralPeopleJoinTogetherSharingOneRole() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);

        List<Membership> added = rd.addMembers(List.of(new Candidate("he.fang", true, false),
                new Candidate("xu.li", true, false), new Candidate("he.fang", true, false)), "annotate", ADDED_AT);

        assertThat(added).containsExactly(new Membership("he.fang", "annotate", ADDED_AT),
                new Membership("xu.li", "annotate", ADDED_AT));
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
                new Candidate(account, employee, platformAdmin)), "write", ADDED_AT))
                .satisfies(thrown -> assertThat(thrown.getClass().getSimpleName()).isEqualTo(refusal));
        assertThat(rd.members()).isEqualTo(before);
        assertThat(rd.roleOf("gao.peng")).isEmpty();
    }

    @Test
    void usMem02Ac6NobodyToAddIsRefused() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);

        assertThatThrownBy(() -> rd.addMembers(List.of(), "write", ADDED_AT))
                .isInstanceOf(NoOneToAddException.class);
        assertThat(rd.members()).hasSize(3);
    }

    @Test
    void usMem02NobodyCanBeAddedToAnArchivedWorkspace() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ARCHIVED);

        assertThatThrownBy(() -> rd.addMembers(List.of(new Candidate("gao.peng", true, false)), "write", ADDED_AT))
                .isInstanceOf(WorkspaceArchivedException.class);
        assertThat(rd.members()).hasSize(3);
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

    @org.junit.jupiter.params.ParameterizedTest(name = "US-MEM-03 AC-1/AC-2: liu.yang changed from read to {0}")
    @org.junit.jupiter.params.provider.ValueSource(strings = {"annotate", "write"})
    void usMem03Ac1Ac2AManagerChangesAMembersRoleAndTheyKeepWhenTheyJoined(String newRole) {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);

        Membership changed = rd.changeMemberRole("li.na", false, "liu.yang", newRole);

        assertThat(changed).isEqualTo(new Membership("liu.yang", newRole, Instant.parse("2026-11-12T14:00:00Z")));
        assertThat(rd.roleOf("liu.yang")).contains(newRole);
        assertThat(rd.roleOf("wang.lei")).contains("write");
        assertThat(rd.members()).hasSize(3);
    }

    @Test
    void usMem03Ac3AManagerCannotChangeTheirOwnRole() {
        Workspace rd = withTwoManagers();
        List<Membership> before = rd.members();

        assertThatThrownBy(() -> rd.changeMemberRole("li.na", false, "li.na", "write"))
                .isInstanceOf(CannotModifySelfException.class);
        assertThat(rd.members()).isEqualTo(before);
    }

    @Test
    void usMem03Ac7AWorkspaceManagerCannotDemoteTheLastManager() {
        // Whoever else may manage members here (the gate already let them in) is not a platform admin.
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);
        List<Membership> before = rd.members();

        assertThatThrownBy(() -> rd.changeMemberRole("wang.lei", false, "li.na", "write"))
                .isInstanceOf(LastManagerException.class);
        assertThat(rd.members()).isEqualTo(before);
        assertThat(rd.managers()).containsExactly("li.na");
    }

    @Test
    void usMem03Ac7WithTwoManagersOneMayDemoteTheOther() {
        Workspace rd = withTwoManagers();

        rd.changeMemberRole("li.na", false, "wang.lei", "read");

        assertThat(rd.managers()).containsExactly("li.na");
    }

    @Test
    void usMem03Ac7APlatformAdminMayDemoteTheLastManager() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);

        rd.changeMemberRole("zhang.wei", true, "li.na", "write");

        assertThat(rd.managers()).isEmpty();
        assertThat(rd.roleOf("li.na")).contains("write");
    }

    @Test
    void usMem03ChangingTheRoleOfSomeoneWhoIsNotAMemberIsRefused() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);

        assertThatThrownBy(() -> rd.changeMemberRole("li.na", false, "gao.peng", "write"))
                .isInstanceOf(MemberNotFoundException.class);
        assertThat(rd.roleOf("gao.peng")).isEmpty();
    }

    @Test
    void usMem03NoRoleChangesInAnArchivedWorkspace() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ARCHIVED);

        assertThatThrownBy(() -> rd.changeMemberRole("zhang.wei", true, "liu.yang", "write"))
                .isInstanceOf(WorkspaceArchivedException.class);
        assertThat(rd.roleOf("liu.yang")).contains("read");
    }

    @Test
    void usMem03Ac4ARemovedMemberNoLongerBelongsAndOthersAreUntouched() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);

        rd.removeMember("li.na", false, "liu.yang");

        assertThat(rd.roleOf("liu.yang")).isEmpty();
        assertThat(rd.members()).extracting(Membership::account).containsExactly("li.na", "wang.lei");
    }

    @Test
    void usMem03Ac6AManagerCannotRemoveThemselves() {
        Workspace rd = withTwoManagers();
        List<Membership> before = rd.members();

        assertThatThrownBy(() -> rd.removeMember("li.na", false, "li.na"))
                .isInstanceOf(CannotModifySelfException.class);
        assertThat(rd.members()).isEqualTo(before);
    }

    @Test
    void usMem03Ac7AWorkspaceManagerCannotRemoveTheLastManager() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);
        List<Membership> before = rd.members();

        assertThatThrownBy(() -> rd.removeMember("wang.lei", false, "li.na"))
                .isInstanceOf(LastManagerException.class);
        assertThat(rd.members()).isEqualTo(before);
    }

    @Test
    void usMem03Ac7WithTwoManagersOneMayRemoveTheOther() {
        Workspace rd = withTwoManagers();

        rd.removeMember("li.na", false, "wang.lei");

        assertThat(rd.managers()).containsExactly("li.na");
        assertThat(rd.roleOf("wang.lei")).isEmpty();
    }

    @Test
    void usMem03Ac7APlatformAdminMayRemoveTheLastManager() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);

        rd.removeMember("zhang.wei", true, "li.na");

        assertThat(rd.managers()).isEmpty();
        assertThat(rd.members()).hasSize(2);
    }

    @Test
    void usMem03RemovingSomeoneWhoIsNotAMemberOrFromAnArchivedWorkspaceIsRefused() {
        Workspace active = rdAgentPlatform(WorkspaceStatus.ACTIVE);
        Workspace archived = rdAgentPlatform(WorkspaceStatus.ARCHIVED);

        assertThatThrownBy(() -> active.removeMember("li.na", false, "gao.peng"))
                .isInstanceOf(MemberNotFoundException.class);
        assertThatThrownBy(() -> archived.removeMember("zhang.wei", true, "liu.yang"))
                .isInstanceOf(WorkspaceArchivedException.class);
        assertThat(active.members()).hasSize(3);
        assertThat(archived.members()).hasSize(3);
    }

    @Test
    void wsDetailAc2RevokingOneOfTwoManagersLeavesThemWriteKeepingWhenTheyJoined() {
        Workspace rd = withTwoManagers();
        Membership before = rd.members().get(1);

        Membership revoked = rd.revokeManager("wang.lei");

        assertThat(revoked).isEqualTo(new Membership("wang.lei", "write", before.joinedAt()));
        assertThat(rd.managers()).containsExactly("li.na");
        assertThat(rd.roleOf("wang.lei")).contains("write");
        assertThat(rd.roleOf("liu.yang")).contains("read");
    }

    @Test
    void wsDetailAc4ThePlatformAdminMayRevokeTheLastManager() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);

        rd.revokeManager("li.na");

        assertThat(rd.managers()).isEmpty();
        assertThat(rd.roleOf("li.na")).contains("write");
        assertThat(rd.members()).hasSize(3);
    }

    @ParameterizedTest(name = "revoking {0}, who does not manage the workspace, is refused")
    @ValueSource(strings = {"wang.lei", "gao.peng"})
    void wsDetailRevokingSomeoneWhoIsNotAManagerIsRefused(String account) {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);
        List<Membership> before = rd.members();

        assertThatThrownBy(() -> rd.revokeManager(account)).isInstanceOf(NotAManagerException.class);
        assertThat(rd.members()).isEqualTo(before);
    }

    @Test
    void wsDetailNoManagerCanBeRevokedInAnArchivedWorkspace() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ARCHIVED);

        assertThatThrownBy(() -> rd.revokeManager("li.na")).isInstanceOf(WorkspaceArchivedException.class);
        assertThat(rd.managers()).containsExactly("li.na");
    }

    private static final Instant ARCHIVED_AT = Instant.parse("2026-12-02T10:00:00Z");

    @Test
    void usWs04ArchivingClosesTheWorkspaceAndKeepsEveryMember() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);

        Workspace archived = rd.archive(2, ARCHIVED_AT);

        assertThat(archived.status()).isEqualTo(WorkspaceStatus.ARCHIVED);
        assertThat(archived.isUsable()).isFalse();
        assertThat(archived.archivedAt()).contains(ARCHIVED_AT);
        assertThat(archived.members()).isEqualTo(rd.members());
    }

    @Test
    void usWs04AnArchivedWorkspaceCannotBeArchivedAgain() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ARCHIVED);

        assertThatThrownBy(() -> rd.archive(2, ARCHIVED_AT)).isInstanceOf(WorkspaceArchivedException.class);
    }

    @Test
    void usWs04Ac6TheLastUnarchivedWorkspaceCannotBeArchived() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);

        assertThatThrownBy(() -> rd.archive(0, ARCHIVED_AT)).isInstanceOf(LastActiveWorkspaceException.class);
        assertThat(rd.isUsable()).isTrue();
    }

    @Test
    void usWs04Ac5RestoringReopensTheWorkspaceWithEveryMemberAsBefore() {
        Workspace archived = rdAgentPlatform(WorkspaceStatus.ACTIVE).archive(1, ARCHIVED_AT);

        Workspace restored = archived.restore();

        assertThat(restored.status()).isEqualTo(WorkspaceStatus.ACTIVE);
        assertThat(restored.isUsable()).isTrue();
        assertThat(restored.archivedAt()).isEmpty();
        assertThat(restored.members()).isEqualTo(archived.members());
        assertThat(restored.roleOf("li.na")).contains("manage");
    }

    @Test
    void usWs04AWorkspaceInUseCannotBeRestored() {
        Workspace rd = rdAgentPlatform(WorkspaceStatus.ACTIVE);

        assertThatThrownBy(rd::restore).isInstanceOf(WorkspaceNotArchivedException.class);
    }

    /** rd-agent-platform with 王磊 appointed a second manager. */
    private static Workspace withTwoManagers() {
        return rdAgentPlatform(WorkspaceStatus.ACTIVE).assignManager(new Candidate("wang.lei", true, false), NOW);
    }

    /** rd-agent-platform as fixtures.md has it: 李娜 Manage, 王磊 Write, 刘洋 Read. */
    private static Workspace agentPlatform() {
        return Workspace.of("id-1", WorkspaceName.of("rd-agent-platform"), WorkspaceStatus.ACTIVE, JOINED, List.of(
                new Membership("li.na", "manage", JOINED),
                new Membership("wang.lei", "write", JOINED),
                new Membership("liu.yang", "read", JOINED)));
    }
}
