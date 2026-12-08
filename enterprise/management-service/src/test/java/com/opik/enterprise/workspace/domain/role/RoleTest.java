package com.opik.enterprise.workspace.domain.role;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** opik-permission-mapping.md §2: the four built-in roles, each listed name by name. */
class RoleTest {

    @ParameterizedTest(name = "{1} holds {2} names")
    @CsvSource({"manage, Manage, 41", "write, Write, 37", "read, Read, 10", "annotate, Annotate, 4"})
    void builtInRolesHoldTheAgreedNumberOfNames(String id, String englishName, int size) {
        Role role = Role.builtIn(id).orElseThrow();

        assertThat(role.name()).isEqualTo(englishName);
        assertThat(role.permissions().size()).isEqualTo(size);
    }

    @Test
    void readHoldsExactlyTheViewNames() {
        assertThat(Role.builtIn(Role.READ_ID).orElseThrow().permissions().permissions()).containsExactlyInAnyOrder(
                Permission.PROJECT_DATA_VIEW, Permission.DASHBOARD_VIEW, Permission.GENERATIVE_UI_VIEW,
                Permission.PROMPT_VIEW, Permission.OPTIMIZATION_RUN_VIEW, Permission.DATASET_VIEW,
                Permission.EXPERIMENT_VIEW, Permission.ANNOTATION_QUEUE_VIEW,
                Permission.ONLINE_EVALUATION_RULE_VIEW, Permission.ALERT_VIEW);
    }

    @Test
    void annotateHoldsExactlyTheAnnotationNames() {
        assertThat(Role.builtIn(Role.ANNOTATE_ID).orElseThrow().permissions().permissions())
                .containsExactlyInAnyOrder(Permission.PROJECT_DATA_VIEW, Permission.TRACE_SPAN_THREAD_ANNOTATE,
                        Permission.ANNOTATION_QUEUE_VIEW, Permission.ANNOTATION_QUEUE_ANNOTATE);
    }

    @Test
    void writeLacksOnlyTheWorkspaceManagementNames() {
        Set<Permission> manage = Role.builtIn(Role.MANAGE_ID).orElseThrow().permissions().permissions();
        Set<Permission> write = Role.builtIn(Role.WRITE_ID).orElseThrow().permissions().permissions();

        assertThat(manage).containsAll(write);
        assertThat(manage.stream().filter(permission -> !write.contains(permission))).containsExactlyInAnyOrder(
                Permission.WORKSPACE_SETTINGS_CONFIGURE, Permission.AI_PROVIDER_UPDATE, Permission.MEMBER_MANAGE,
                Permission.SERVICE_ACCOUNT_MANAGE);
    }

    @Test
    void theTwoNotEnabledNamesAreGrantedToNoRole() {
        assertThat(Permission.values()).hasSize(43);
        assertThat(Role.builtIns()).allSatisfy(role -> assertThat(role.permissions().permissions())
                .doesNotContain(Permission.ORIGINAL_DATA_VIEW, Permission.ANNOTATION_QUEUE_RESULTS_EXPORT));
    }

    @Test
    void ac3TheCatalogInUseHas41NamesInFiveGroupsInRuleOneOrder() {
        List<Permission> inUse = Permission.inUse();

        assertThat(inUse).hasSize(41).doesNotContain(Permission.ORIGINAL_DATA_VIEW,
                Permission.ANNOTATION_QUEUE_RESULTS_EXPORT);
        assertThat(inUse.stream().map(Permission::group).distinct()).containsExactly(Permission.Group.OBSERVABILITY,
                Permission.Group.DEVELOPMENT, Permission.Group.EVALUATION, Permission.Group.PRODUCTION,
                Permission.Group.WORKSPACE_MANAGEMENT);
        assertThat(inUse.stream().collect(Collectors.groupingBy(Permission::group, Collectors.counting())))
                .containsExactlyInAnyOrderEntriesOf(Map.of(Permission.Group.OBSERVABILITY, 14L,
                        Permission.Group.DEVELOPMENT, 8L, Permission.Group.EVALUATION, 11L,
                        Permission.Group.PRODUCTION, 4L, Permission.Group.WORKSPACE_MANAGEMENT, 4L));
        assertThat(inUse.get(1).permissionName()).isEqualTo("project_create");
    }

    @Test
    void ac3TheManagementServiceAddsExactlyFiveOfItsOwnNames() {
        assertThat(Arrays.stream(Permission.values()).filter(Permission::own)).containsExactlyInAnyOrder(
                Permission.PLAYGROUND_USE, Permission.ONLINE_EVALUATION_RULE_VIEW, Permission.ALERT_VIEW,
                Permission.MEMBER_MANAGE, Permission.SERVICE_ACCOUNT_MANAGE);
    }

    @ParameterizedTest(name = "AC-4: {0} cannot be revised or retired")
    @ValueSource(strings = {"manage", "write", "annotate", "read"})
    void ac4ABuiltInRoleRefusesToBeRevisedOrRetired(String id) {
        Role role = Role.builtIn(id).orElseThrow();

        assertThat(role.kind()).isEqualTo(Role.Kind.BUILT_IN);
        assertThatThrownBy(() -> role.revise("Renamed", null, Role.READ_ID, Set.of(), Set.of()))
                .isInstanceOf(BuiltInRoleImmutableException.class);
        assertThatThrownBy(() -> role.retire(0)).isInstanceOf(BuiltInRoleImmutableException.class);
    }

    @Test
    void usRole02Ac1ACustomRoleHoldsItsBaseRolePlusAddedMinusRemovedNames() {
        Role evaluator = Role.defineCustom("r-1", "评测员", "在标注的基础上，可查看数据集、实验和提示词。",
                Role.ANNOTATE_ID,
                Set.of(Permission.DATASET_VIEW, Permission.EXPERIMENT_VIEW, Permission.PROMPT_VIEW),
                Set.of(Permission.TRACE_SPAN_THREAD_ANNOTATE));

        assertThat(evaluator.kind()).isEqualTo(Role.Kind.CUSTOM);
        assertThat(evaluator.id()).isEqualTo("r-1");
        assertThat(evaluator.name()).isEqualTo("评测员");
        assertThat(evaluator.description()).isEqualTo("在标注的基础上，可查看数据集、实验和提示词。");
        assertThat(evaluator.baseRoleId()).contains(Role.ANNOTATE_ID);
        assertThat(evaluator.permissions().permissions()).containsExactlyInAnyOrder(Permission.PROJECT_DATA_VIEW,
                Permission.ANNOTATION_QUEUE_VIEW, Permission.ANNOTATION_QUEUE_ANNOTATE, Permission.DATASET_VIEW,
                Permission.EXPERIMENT_VIEW, Permission.PROMPT_VIEW);
        assertThat(evaluator.added()).containsExactlyInAnyOrder(Permission.DATASET_VIEW, Permission.EXPERIMENT_VIEW,
                Permission.PROMPT_VIEW);
        assertThat(evaluator.removed()).containsExactly(Permission.TRACE_SPAN_THREAD_ANNOTATE);
    }

    @Test
    void usRole02Ac1AdjustingAddsAndRemovesNamesWithoutChangingTheOriginalSet() {
        PermissionSet read = Role.builtIn(Role.READ_ID).orElseThrow().permissions();

        PermissionSet adjusted = read.adjust(Set.of(Permission.TRACE_SPAN_THREAD_ANNOTATE),
                Set.of(Permission.DASHBOARD_VIEW));

        assertThat(adjusted.permissions()).contains(Permission.TRACE_SPAN_THREAD_ANNOTATE)
                .doesNotContain(Permission.DASHBOARD_VIEW).hasSize(10);
        assertThat(read.permissions()).contains(Permission.DASHBOARD_VIEW)
                .doesNotContain(Permission.TRACE_SPAN_THREAD_ANNOTATE);
    }

    @Test
    void usRole02Ac1AdjustmentsThatRestateTheBaseRoleAreNotKept() {
        Role role = Role.defineCustom("r-2", "复核员", null, Role.READ_ID,
                Set.of(Permission.DASHBOARD_VIEW, Permission.TRACE_SPAN_THREAD_ANNOTATE),
                Set.of(Permission.PROJECT_DELETE));

        assertThat(role.added()).containsExactly(Permission.TRACE_SPAN_THREAD_ANNOTATE);
        assertThat(role.removed()).isEmpty();
        assertThat(role.description()).isEmpty();
    }

    @ParameterizedTest(name = "AC-3: a custom role cannot add {0}")
    @ValueSource(strings = {"WORKSPACE_SETTINGS_CONFIGURE", "AI_PROVIDER_UPDATE", "MEMBER_MANAGE",
            "SERVICE_ACCOUNT_MANAGE", "ORIGINAL_DATA_VIEW", "ANNOTATION_QUEUE_RESULTS_EXPORT"})
    void usRole02Ac3ACustomRoleRefusesWorkspaceManagementAndNotEnabledNames(Permission locked) {
        assertThatThrownBy(() -> Role.defineCustom("r-3", "越权", null, Role.WRITE_ID, Set.of(locked), Set.of()))
                .isInstanceOf(PermissionNotAdjustableException.class)
                .hasMessageContaining(locked.permissionName());
        assertThatThrownBy(() -> Role.defineCustom("r-3", "越权", null, Role.WRITE_ID, Set.of(), Set.of(locked)))
                .isInstanceOf(PermissionNotAdjustableException.class);
    }

    @ParameterizedTest(name = "AC-3: {0} cannot be a base role")
    @ValueSource(strings = {"manage", "no-such-role", ""})
    void usRole02Ac3OnlyWriteAnnotateOrReadCanBeTheBaseRole(String baseRoleId) {
        assertThatThrownBy(() -> Role.defineCustom("r-4", "超管", null, baseRoleId, Set.of(), Set.of()))
                .isInstanceOf(InvalidBaseRoleException.class);
        assertThatThrownBy(() -> Role.defineCustom("r-4", "超管", null, null, Set.of(), Set.of()))
                .isInstanceOf(InvalidBaseRoleException.class);
    }

    @ParameterizedTest(name = "AC-4: name \"{0}\" is required")
    @ValueSource(strings = {"", "   "})
    void usRole02Ac4ACustomRoleNeedsAName(String name) {
        assertThatThrownBy(() -> Role.defineCustom("r-5", name, null, Role.READ_ID, Set.of(), Set.of()))
                .isInstanceOf(InvalidRoleNameException.class)
                .extracting("reason").isEqualTo(InvalidRoleNameException.Reason.REQUIRED);
        assertThatThrownBy(() -> Role.defineCustom("r-5", null, null, Role.READ_ID, Set.of(), Set.of()))
                .isInstanceOf(InvalidRoleNameException.class);
    }

    @Test
    void usRole02Ac4ANameLongerThan64CharactersIsRefused() {
        assertThatThrownBy(() -> Role.defineCustom("r-5", "评".repeat(65), null, Role.READ_ID, Set.of(), Set.of()))
                .isInstanceOf(InvalidRoleNameException.class)
                .extracting("reason").isEqualTo(InvalidRoleNameException.Reason.TOO_LONG);
        assertThat(Role.defineCustom("r-5", "评".repeat(64), null, Role.READ_ID, Set.of(), Set.of()).name())
                .hasSize(64);
    }

    @ParameterizedTest(name = "AC-4: \"{0}\" is a default role's name")
    @ValueSource(strings = {"管理", "Manage", "读写", "Write", "标注", "Annotate", "只读", "Read", "write", " READ "})
    void usRole02Ac4ACustomRoleCannotTakeADefaultRolesChineseOrEnglishName(String name) {
        assertThatThrownBy(() -> Role.defineCustom("r-6", name, null, Role.READ_ID, Set.of(), Set.of()))
                .isInstanceOf(RoleNameTakenException.class);
    }

    @Test
    void usRole02Ac4TheNameIsTrimmed() {
        assertThat(Role.defineCustom("r-7", "  评测员 ", null, Role.READ_ID, Set.of(), Set.of()).name())
                .isEqualTo("评测员");
    }

    @ParameterizedTest(name = "AC-6: copying {0} starts from {1}")
    @CsvSource({"read, read", "annotate, annotate", "write, write", "manage, write"})
    void usRole02Ac6ACopyOfADefaultRoleStartsFromItAndCopyingManageStartsFromWrite(String sourceId,
            String expectedBase) {
        Role copy = Role.copyOf("r-8", "副本角色", Role.builtIn(sourceId).orElseThrow());

        assertThat(copy.kind()).isEqualTo(Role.Kind.CUSTOM);
        assertThat(copy.name()).isEqualTo("副本角色");
        assertThat(copy.baseRoleId()).contains(expectedBase);
        assertThat(copy.added()).isEmpty();
        assertThat(copy.removed()).isEmpty();
        assertThat(copy.permissions().permissions())
                .isEqualTo(Role.builtIn(expectedBase).orElseThrow().permissions().permissions())
                .doesNotContain(Permission.WORKSPACE_SETTINGS_CONFIGURE, Permission.AI_PROVIDER_UPDATE,
                        Permission.MEMBER_MANAGE, Permission.SERVICE_ACCOUNT_MANAGE);
    }

    @Test
    void usRole02Ac6ACopyOfACustomRoleKeepsItsBaseRoleAdjustmentsAndDescription() {
        Role evaluator = Role.defineCustom("r-1", "评测员", "在标注的基础上，可查看数据集、实验和提示词。", Role.ANNOTATE_ID,
                Set.of(Permission.DATASET_VIEW, Permission.EXPERIMENT_VIEW, Permission.PROMPT_VIEW),
                Set.of(Permission.TRACE_SPAN_THREAD_ANNOTATE));

        Role copy = Role.copyOf("r-9", "评测员 副本", evaluator);

        assertThat(copy.id()).isEqualTo("r-9");
        assertThat(copy.baseRoleId()).contains(Role.ANNOTATE_ID);
        assertThat(copy.added()).isEqualTo(evaluator.added());
        assertThat(copy.removed()).isEqualTo(evaluator.removed());
        assertThat(copy.description()).isEqualTo(evaluator.description());
        assertThat(copy.permissions().permissions()).isEqualTo(evaluator.permissions().permissions());
    }

    private static Role evaluator() {
        return Role.defineCustom("r-1", "评测员", "在标注的基础上，可查看数据集、实验和提示词。", Role.ANNOTATE_ID,
                Set.of(Permission.DATASET_VIEW, Permission.EXPERIMENT_VIEW, Permission.PROMPT_VIEW), Set.of());
    }

    @Test
    void usRole03Ac2RevisingEvaluatorWithoutPromptViewTakesItAwayAndKeepsTheRest() {
        Role revised = evaluator().revise("评测员", "可查看数据集和实验。", Role.ANNOTATE_ID,
                Set.of(Permission.DATASET_VIEW, Permission.EXPERIMENT_VIEW), Set.of());

        assertThat(revised.id()).isEqualTo("r-1");
        assertThat(revised.kind()).isEqualTo(Role.Kind.CUSTOM);
        assertThat(revised.name()).isEqualTo("评测员");
        assertThat(revised.description()).isEqualTo("可查看数据集和实验。");
        assertThat(revised.added()).containsExactlyInAnyOrder(Permission.DATASET_VIEW, Permission.EXPERIMENT_VIEW);
        assertThat(revised.permissions().permissions()).containsExactlyInAnyOrder(Permission.PROJECT_DATA_VIEW,
                Permission.TRACE_SPAN_THREAD_ANNOTATE, Permission.ANNOTATION_QUEUE_VIEW,
                Permission.ANNOTATION_QUEUE_ANNOTATE, Permission.DATASET_VIEW, Permission.EXPERIMENT_VIEW);
    }

    @Test
    void usRole03Ac2SwitchingTheBaseRoleRecomputesAndDropsAdjustmentsTheNewBaseAlreadyStates() {
        Role revised = evaluator().revise("评测员", null, Role.READ_ID,
                Set.of(Permission.DATASET_VIEW, Permission.TRACE_SPAN_THREAD_ANNOTATE),
                Set.of(Permission.DASHBOARD_VIEW, Permission.ANNOTATION_QUEUE_ANNOTATE));

        assertThat(revised.baseRoleId()).contains(Role.READ_ID);
        assertThat(revised.added()).containsExactly(Permission.TRACE_SPAN_THREAD_ANNOTATE);
        assertThat(revised.removed()).containsExactly(Permission.DASHBOARD_VIEW);
        assertThat(revised.permissions().permissions()).contains(Permission.TRACE_SPAN_THREAD_ANNOTATE,
                Permission.DATASET_VIEW).doesNotContain(Permission.DASHBOARD_VIEW, Permission.ANNOTATION_QUEUE_ANNOTATE);
    }

    @ParameterizedTest(name = "AC-2: revising cannot take base role {0}")
    @ValueSource(strings = {"manage", "no-such-role"})
    void usRole03Ac2ARevisedRoleStillStartsFromWriteAnnotateOrRead(String baseRoleId) {
        assertThatThrownBy(() -> evaluator().revise("评测员", null, baseRoleId, Set.of(), Set.of()))
                .isInstanceOf(InvalidBaseRoleException.class);
    }

    @ParameterizedTest(name = "AC-2: revising cannot add {0}")
    @ValueSource(strings = {"MEMBER_MANAGE", "ORIGINAL_DATA_VIEW"})
    void usRole03Ac2ARevisedRoleStillRefusesWorkspaceManagementAndNotEnabledNames(Permission locked) {
        assertThatThrownBy(() -> evaluator().revise("评测员", null, Role.WRITE_ID, Set.of(locked), Set.of()))
                .isInstanceOf(PermissionNotAdjustableException.class);
    }

    @Test
    void usRole03Ac2ARevisedNameIsStillRequiredAndAtMost64Characters() {
        assertThatThrownBy(() -> evaluator().revise("  ", null, Role.ANNOTATE_ID, Set.of(), Set.of()))
                .isInstanceOf(InvalidRoleNameException.class);
        assertThatThrownBy(() -> evaluator().revise("评".repeat(65), null, Role.ANNOTATE_ID, Set.of(), Set.of()))
                .isInstanceOf(InvalidRoleNameException.class);
    }

    @Test
    void usRole03Ac3ARoleSomeoneUsesCannotBeRetired() {
        assertThatThrownBy(() -> evaluator().retire(1))
                .isInstanceOf(RoleInUseException.class)
                .extracting("membersUsing").isEqualTo(1L);
    }

    @Test
    void usRole03Ac4ARoleNobodyUsesCanBeRetired() {
        evaluator().retire(0);
    }

    @ParameterizedTest(name = "AC-5: renaming to \"{0}\" is refused")
    @ValueSource(strings = {"只读", "Read", "read", " 管理 "})
    void usRole03Ac5ARenameCannotTakeADefaultRolesName(String name) {
        assertThatThrownBy(() -> evaluator().revise(name, null, Role.ANNOTATE_ID, Set.of(), Set.of()))
                .isInstanceOf(RoleNameTakenException.class);
    }
}
