package com.opik.enterprise.workspace.north.remote;

import static org.assertj.core.api.Assertions.assertThat;

import com.opik.enterprise.workspace.domain.Requirement;
import com.opik.enterprise.workspace.domain.role.Permission;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The anti-corruption layer only recognises what a callback needs; it never grants anything itself. */
class OpikCallbackTranslatorTest {

    private final OpikCallbackTranslator translator = new OpikCallbackTranslator();

    @Test
    void declaredNamesFromTheCatalogBecomeThePermissionsNeeded() {
        assertThat(translator.translate("/v1/private/datasets/x/items/from-traces",
                List.of("project_data_view", "dataset_edit")))
                .isEqualTo(Requirement.permissions(Set.of(Permission.PROJECT_DATA_VIEW, Permission.DATASET_EDIT)));
    }

    @Test
    void aNameOutsideTheCatalogIsUnrecognised() {
        assertThat(translator.translate("/v1/private/projects", List.of("made_up_permission")))
                .as("AC-9").isEqualTo(Requirement.unrecognized());
        assertThat(translator.translate("/v1/private/projects", List.of("project_data_view", "made_up_permission")))
                .as("one unknown name among known ones").isEqualTo(Requirement.unrecognized());
    }

    @Test
    void withoutNamesAnAddressOutsideTheAddressTableIsUnrecognised() {
        assertThat(translator.translate("/v1/private/not-an-opik-endpoint", List.of()))
                .as("AC-10").isEqualTo(Requirement.unrecognized());
        assertThat(translator.translate(null, List.of())).isEqualTo(Requirement.unrecognized());
    }

    @Test
    void withoutNamesAWriteAddressNeedsTheNameTheAddressTableMapsItTo() {
        assertThat(translator.translate("/v1/private/otel/v1/traces", List.of()))
                .as("AC-7: OTLP ingestion").isEqualTo(Requirement.permissions(Set.of(Permission.TRACE_SPAN_THREAD_LOG)));
        assertThat(translator.translate("/v1/private/traces/threads/delete", List.of()))
                .as("a literal segment wins over a path variable")
                .isEqualTo(Requirement.permissions(Set.of(Permission.TRACE_DELETE)));
    }

    @Test
    void withoutNamesAReadAddressNeedsMembershipOnly() {
        assertThat(translator.translate("/v1/private/traces", List.of()))
                .as("AC-8: trace list").isEqualTo(Requirement.member());
        assertThat(translator.translate("/v1/private/traces/0190a1b2-0000-7000-8000-000000000001", List.of()))
                .as("path variables match any one segment").isEqualTo(Requirement.member());
        assertThat(translator.translate("/v1/private/traces/", List.of()))
                .as("a trailing slash is the same address").isEqualTo(Requirement.member());
    }

    @ParameterizedTest(name = "{0} needs {1}")
    @CsvSource({
            "/v1/private/attachment/upload-start,                           TRACE_SPAN_THREAD_LOG",
            "/v1/private/attachment/delete,                                 TRACE_DELETE",
            "/v1/private/projects/0190a1b2,                                 PROJECT_CREATE",
            "/v1/private/chat/completions,                                  PLAYGROUND_USE",
            "/v1/private/local-runners/r1/bridge/commands/c1/results,       PLAYGROUND_USE",
            "/v1/private/pairing/sessions/s1/activate,                      PLAYGROUND_USE",
            "/v1/private/ollama/test-connection,                            AI_PROVIDER_UPDATE",
            "/v1/private/retention/rules/r1,                                WORKSPACE_SETTINGS_CONFIGURE",
            "/v1/private/feedback-definitions/delete,                       WORKSPACE_SETTINGS_CONFIGURE",
            "/v1/private/assertion-results,                                 EXPERIMENT_CREATE",
            "/v1/private/agent-configs/blueprints/projects/p1/masks/m1,     PROMPT_EDIT"})
    void mappedWriteAddressesNeedTheNameFromTheMapping(String path, Permission permission) {
        assertThat(translator.translate(path, List.of())).isEqualTo(Requirement.permissions(Set.of(permission)));
    }

    @ParameterizedTest(name = "{0} needs membership only")
    @CsvSource({"/v1/private/feedback-definitions/f1", "/v1/private/workspaces/metrics",
            "/v1/private/agent-configs/blueprints/environments/prod/projects/p1", "/v1/private/workspace-permissions",
            "/v1/private/spans/s1/comments/c1"})
    void readAddressesNeedMembershipOnly(String path) {
        assertThat(translator.translate(path, List.of())).isEqualTo(Requirement.member());
    }
}
