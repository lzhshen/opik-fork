package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/**
 * Opik's API-key callback was refused (CAP-OPIK-AUTH). Published after deciding, outside any transaction; audit
 * records it on its own thread so the callback is never held up (ADR-0004). {@code serviceAccountName} is whose key
 * it is or was, null for a key nobody ever held; {@code workspaceName} is the workspace asked for; {@code reason} is
 * one of {@code INVALID_KEY}, {@code DELETED_KEY}, {@code NO_WORKSPACE_ACCESS}, {@code WORKSPACE_ARCHIVED},
 * {@code MISSING_PERMISSION}; {@code sourceIp} is where the callback came from. Never carries the key.
 */
public record KeyAccessDenied(String serviceAccountName, String workspaceName, String reason, String sourceIp,
        Instant occurredAt) {
}
