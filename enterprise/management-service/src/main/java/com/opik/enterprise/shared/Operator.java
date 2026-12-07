package com.opik.enterprise.shared;

/** Who is performing a management operation, as let in by the entry check. */
public record Operator(String account, boolean platformAdmin) {

    /** The request attribute under which the entry check hands the operator to the entry point. */
    public static final String REQUEST_ATTRIBUTE = "com.opik.enterprise.shared.Operator";
}
