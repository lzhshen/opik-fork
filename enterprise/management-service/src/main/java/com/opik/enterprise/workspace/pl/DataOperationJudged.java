package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/**
 * One of Opik's callbacks asked about a request that deletes data, and was answered (CAP-OPIK-AUTH). Published after
 * deciding, outside any transaction; audit records it on its own thread so the callback is never held up (ADR-0004).
 * {@code actorAccount} is null for a service account, which acts under {@code actorName}; {@code path} is the address
 * the request went to, as the callback carries neither the method nor how many items (Q4); {@code allowed} is whether
 * the request was let through; {@code sourceIp} is where the callback came from. Never carries the key or session.
 */
public record DataOperationJudged(String actorAccount, String actorName, DataOperationKind operation,
        String workspaceName, String path, boolean allowed, String sourceIp, Instant occurredAt) {
}
