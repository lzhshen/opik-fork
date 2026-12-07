package com.opik.enterprise.workspace.south.port;

import com.opik.enterprise.workspace.domain.role.Role;
import java.util.List;
import java.util.Optional;

/** Where roles are kept. */
public interface RoleRepository {

    Optional<Role> findById(String roleId);

    /** Every role: Manage, Write, Annotate, Read first. */
    List<Role> findAll();
}
