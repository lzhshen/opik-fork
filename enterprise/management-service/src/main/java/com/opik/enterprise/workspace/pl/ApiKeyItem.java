package com.opik.enterprise.workspace.pl;

import java.time.Instant;

/** One row of a service account's key list: only the prefix and times, never the secret or its digest. */
public record ApiKeyItem(String id, String prefix, Instant createdAt, Instant lastUsedAt) {
}
