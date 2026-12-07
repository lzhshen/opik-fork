package com.opik.enterprise.workspace.pl;

/**
 * The admin console overview's service account numbers ({@code getServiceAccountSummary}): those in effect in a
 * workspace still in use, and the requests waiting for approval (rule 4).
 */
public record ServiceAccountCounts(int activeCount, int pendingApprovalCount) {
}
