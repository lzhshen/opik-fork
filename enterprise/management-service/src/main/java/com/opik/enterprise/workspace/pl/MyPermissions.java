package com.opik.enterprise.workspace.pl;

import java.util.List;

/**
 * What the signed-in person may do in one workspace: the id and name of the role they act with
 * ({@code Manage / Write / Annotate / Read} for the built-ins) and the permission names it grants, sorted.
 */
public record MyPermissions(String roleId, String role, List<String> permissions) {
}
