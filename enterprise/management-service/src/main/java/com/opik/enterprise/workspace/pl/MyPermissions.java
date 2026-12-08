package com.opik.enterprise.workspace.pl;

import java.util.List;

/**
 * What the signed-in person may do in one workspace: the id and name of the role they act with
 * ({@code Manage / Write / Annotate / Read} for the built-ins), what a custom role is for as typed ({@code null} for
 * the built-ins, whose wording the page has in both languages) and the permission names it grants, sorted.
 */
public record MyPermissions(String roleId, String role, String roleDescription, List<String> permissions) {
}
