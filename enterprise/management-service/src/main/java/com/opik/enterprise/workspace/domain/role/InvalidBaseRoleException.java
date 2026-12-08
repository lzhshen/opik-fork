package com.opik.enterprise.workspace.domain.role;

/** A custom role starts from Write, Annotate or Read, never from Manage (rules.md §6). */
public class InvalidBaseRoleException extends RuntimeException {

    public InvalidBaseRoleException(String baseRoleId) {
        super("A custom role starts from Write, Annotate or Read, not: " + baseRoleId);
    }
}
