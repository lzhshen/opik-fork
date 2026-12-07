package com.opik.enterprise.workspace.domain.workspace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** US-WS-01: creating a workspace, with or without a first manager (rule 2). */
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
}
