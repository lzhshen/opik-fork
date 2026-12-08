package com.opik.enterprise.identity.pl;

/** Who a valid session belongs to: the account, the person's name and whether they are a platform admin. */
public record SessionPrincipal(String account, String name, boolean platformAdmin) {
}
