package com.opik.enterprise.workspace.pl;

/**
 * A workspace the signed-in person can enter: what the page lands them in and offers them to switch to, with the name
 * of the role they hold there (a platform admin counts as Manage everywhere, rule 1).
 */
public record MyWorkspace(String name, String role) {
}
