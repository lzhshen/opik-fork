package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.workspace.domain.Requirement;
import com.opik.enterprise.workspace.domain.role.Permission;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Anti-corruption layer for Opik's callbacks: recognises what a callback needs. It only recognises and never decides:
 * anything it cannot recognise is handed on as {@link Requirement#unrecognized()}, and refusing is
 * {@code AccessDecision}'s job, so a gap here can only ever refuse, never let a request through.
 */
final class OpikCallbackTranslator {

    private final OpikAddressTable addressTable = OpikAddressTable.baseline();

    Requirement translate(String path, List<String> requiredPermissions) {
        if (requiredPermissions.isEmpty()) {
            return path == null ? Requirement.unrecognized()
                    : addressTable.requirementFor(path).orElse(Requirement.unrecognized());
        }
        Set<Permission> needed = EnumSet.noneOf(Permission.class);
        for (String name : requiredPermissions) {
            Optional<Permission> permission = Permission.named(name);
            if (permission.isEmpty()) {
                return Requirement.unrecognized();
            }
            needed.add(permission.get());
        }
        return Requirement.permissions(needed);
    }
}
