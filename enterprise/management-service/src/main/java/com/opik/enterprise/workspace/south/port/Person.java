package com.opik.enterprise.workspace.south.port;

/** One account as identity knows it: whether the directory has them, whether a platform admin, and the name. */
public record Person(String account, boolean employee, boolean platformAdmin, String name) {
}
