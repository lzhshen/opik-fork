package com.opik.enterprise.workspace.domain.serviceaccount;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRuleViolation.Rule;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** The service account aggregate's own rules (rules.md §4), without Spring or a database. */
class ServiceAccountTest {

    private static final Instant NOW = Instant.parse("2026-12-07T09:00:00Z");

    @Test
    void ac2AManagersApplicationWaitsForApprovalWithNoKeys() {
        ServiceAccount applied = ServiceAccount.apply("sa-1", "ws-rd", true, "search-eval-ci",
                ServiceAccountRole.of("Write"), "搜索组流水线写入评测结果", "li.na", NOW);

        assertThat(applied.status()).isEqualTo(ServiceAccountStatus.PENDING_APPROVAL);
        assertThat(applied.name()).isEqualTo("search-eval-ci");
        assertThat(applied.role()).isEqualTo(ServiceAccountRole.WRITE);
        assertThat(applied.purpose()).isEqualTo("搜索组流水线写入评测结果");
        assertThat(applied.requestedBy()).isEqualTo("li.na");
        assertThat(applied.keyCount()).isZero();
        assertThat(applied.lastUsedAt()).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void ac3ANameIsRequired(String name) {
        assertThatThrownBy(() -> ServiceAccount.apply("sa-1", "ws-rd", true, name, ServiceAccountRole.READ,
                "搜索组流水线写入评测结果", "li.na", NOW))
                .isInstanceOfSatisfying(ServiceAccountRuleViolation.class,
                        refused -> assertThat(refused.rule()).isEqualTo(Rule.NAME_REQUIRED));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void ac3APurposeIsRequired(String purpose) {
        assertThatThrownBy(() -> ServiceAccount.apply("sa-1", "ws-rd", true, "search-eval-ci",
                ServiceAccountRole.READ, purpose, "li.na", NOW))
                .isInstanceOfSatisfying(ServiceAccountRuleViolation.class,
                        refused -> assertThat(refused.rule()).isEqualTo(Rule.PURPOSE_REQUIRED));
    }

    @Test
    void anArchivedWorkspaceTakesNoApplication() {
        assertThatThrownBy(() -> ServiceAccount.apply("sa-1", "ws-rd", false, "search-eval-ci",
                ServiceAccountRole.READ, "搜索组流水线写入评测结果", "li.na", NOW))
                .isInstanceOfSatisfying(ServiceAccountRuleViolation.class,
                        refused -> assertThat(refused.rule()).isEqualTo(Rule.WORKSPACE_ARCHIVED));
    }

    @ParameterizedTest
    @CsvSource({"Read, READ", "read, READ", "Write, WRITE", "write, WRITE"})
    void ac4OnlyReadAndWriteAreAccepted(String asked, ServiceAccountRole expected) {
        assertThat(ServiceAccountRole.of(asked)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Manage", "manage", "Annotate", "评测员", "custom"})
    void ac4NoOtherRoleIsAccepted(String asked) {
        assertThatThrownBy(() -> ServiceAccountRole.of(asked))
                .isInstanceOfSatisfying(ServiceAccountRuleViolation.class,
                        refused -> assertThat(refused.rule()).isEqualTo(Rule.ROLE_NOT_ALLOWED));
    }

    @ParameterizedTest
    @NullAndEmptySource
    void ac4ReadIsTheDefault(String asked) {
        assertThat(ServiceAccountRole.of(asked)).isEqualTo(ServiceAccountRole.READ);
    }
}
