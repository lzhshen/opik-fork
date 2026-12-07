package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.workspace.domain.Requirement;
import com.opik.enterprise.workspace.domain.role.Permission;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Anti-corruption layer for Opik's callbacks: recognises what a callback needs. It only recognises and never decides;
 * refusing is {@code AccessDecision}'s job.
 */
final class OpikCallbackTranslator {

    Requirement translate(String path, List<String> requiredPermissions) {
        return Requirement.permissions(requiredPermissions.stream()
                .map(name -> Permission.named(name).orElseThrow())
                .collect(Collectors.toSet()));
    }
}
