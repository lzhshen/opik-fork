package com.opik.enterprise.identity.domain.user;

/** Who a live session belongs to right now. */
public record Principal(String account, boolean platformAdmin) {
}
