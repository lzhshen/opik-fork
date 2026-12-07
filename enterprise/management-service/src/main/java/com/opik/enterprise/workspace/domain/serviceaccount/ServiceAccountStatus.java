package com.opik.enterprise.workspace.domain.serviceaccount;

/** Rules.md §4: applied for and waiting for a platform admin, or in effect. Withdrawn or rejected ones are not kept. */
public enum ServiceAccountStatus {
    PENDING_APPROVAL, ACTIVE
}
