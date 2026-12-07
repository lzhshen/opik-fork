package com.opik.enterprise.identity.pl;

/** Who a valid session belongs to: the account and whether they are a platform admin. */
public record SessionPrincipal(String account, boolean platformAdmin) {
}
