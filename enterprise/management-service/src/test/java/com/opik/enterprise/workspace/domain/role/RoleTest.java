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
        assertThatThrownBy(role::revise).isInstanceOf(BuiltInRoleImmutableException.class);
        assertThatThrownBy(role::retire).isInstanceOf(BuiltInRoleImmutableException.class);
    }
}
