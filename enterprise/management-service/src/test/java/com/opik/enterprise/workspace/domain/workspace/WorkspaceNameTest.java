package com.opik.enterprise.workspace.domain.workspace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** US-WS-01 AC-5: at least 3 characters, only lowercase letters, numbers and dashes, not starting with a dash. */
class WorkspaceNameTest {

    @ParameterizedTest(name = "AC-5: \"{0}\" is refused")
    @NullSource
    @ValueSource(strings = {"ab", "Rd Search", "-search", "", "rd search", "RD-SEARCH", "rd_search", "rd.search",
            "搜索组"})
    void namesBreakingTheRuleAreRefused(String text) {
        assertThatThrownBy(() -> WorkspaceName.of(text)).isInstanceOf(InvalidWorkspaceNameException.class);
    }

    @ParameterizedTest(name = "AC-5: \"{0}\" is accepted")
    @ValueSource(strings = {"rd-search-team", "a0-", "123", "cs-chatbot"})
    void namesFollowingTheRuleAreAccepted(String text) {
        assertThat(WorkspaceName.of(text).value()).isEqualTo(text);
    }
}
