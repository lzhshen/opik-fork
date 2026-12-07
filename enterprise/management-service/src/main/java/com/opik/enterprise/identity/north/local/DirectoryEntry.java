package com.opik.enterprise.identity.north.local;

/**
 * One employee found in the directory, with what someone picking people needs to know: whether they are a platform
 * admin (who cannot be put into a workspace) and whether they have never signed in.
 */
public record DirectoryEntry(String account, String name, String department, boolean platformAdmin,
        boolean neverSignedIn) {
}
