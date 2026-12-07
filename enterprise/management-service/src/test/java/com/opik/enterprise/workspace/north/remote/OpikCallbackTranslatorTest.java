package com.opik.enterprise.workspace.north.remote;

import static org.assertj.core.api.Assertions.assertThat;

import com.opik.enterprise.workspace.domain.Requirement;
import com.opik.enterprise.workspace.domain.role.Permission;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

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
}
