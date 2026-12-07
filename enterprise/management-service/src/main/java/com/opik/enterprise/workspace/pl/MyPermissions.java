package com.opik.enterprise.workspace.pl;

import java.util.List;

/**
 * What the signed-in person may do in one workspace: the role they act with ({@code Manage / Write / Annotate / Read}
 * for the built-ins) and the permission names it grants, sorted. The page builds its menus from it.
 */
public record MyPermissions(String role, List<String> permissions) {
}
