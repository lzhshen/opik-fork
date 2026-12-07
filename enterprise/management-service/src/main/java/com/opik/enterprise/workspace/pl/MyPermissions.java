package com.opik.enterprise.workspace.pl;

import java.util.List;

/** The role the signed-in person acts with in a workspace and the permission names it grants (rule 1). */
public record MyPermissions(String roleId, String roleName, List<String> permissions) {
}
