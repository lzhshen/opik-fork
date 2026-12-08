package com.opik.enterprise.workspace.domain.role;

/**
 * A custom role may only add or remove names in use outside "workspace management" (rules.md §6): the four names only
 * Manage holds, the two not enabled and names outside the catalog are refused.
 */
public class PermissionNotAdjustableException extends RuntimeException {

    public PermissionNotAdjustableException(String permissionName) {
        super("A custom role cannot add or remove this permission: " + permissionName);
    }
}
