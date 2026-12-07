package com.opik.enterprise.workspace.domain.serviceaccount;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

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
}
