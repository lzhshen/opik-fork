package com.opik.enterprise.identity.south.adapter;

/** The employee-directory adapters a deployment can select. */
public enum EmployeeDirectoryKind {
    /** The local directory table: seeded from a file, joined by everyone who signs in (Q2). */
    LOCAL,
    /** In-memory sample people, can be arranged to be unavailable. */
    STUB
}
