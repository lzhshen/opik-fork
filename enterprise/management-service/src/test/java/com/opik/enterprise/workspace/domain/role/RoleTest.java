package com.opik.enterprise.workspace.domain.role;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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
}
