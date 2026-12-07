package com.opik.enterprise.usage.south;

/** {@code enterprise.usage.source}: which CAP-USAGE adapter is in use (Q8 is still open, design §3.5). */
public enum UsageSourceKind {
    /** fixtures.md's usage sample, for local runs and tests. */
    STUB,
    /** No source yet: every collection fails and the pages show "no data". */
    UNAVAILABLE
}
