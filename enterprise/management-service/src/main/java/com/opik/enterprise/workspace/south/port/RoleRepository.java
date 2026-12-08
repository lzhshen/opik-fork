package com.opik.enterprise.workspace.south.port;

import com.opik.enterprise.workspace.domain.role.Role;
import java.util.List;
import java.util.Optional;

/** Where roles are kept. */
public interface RoleRepository {

    Optional<Role> findById(String roleId);

    /** Every role: Manage, Write, Annotate, Read first, then the custom roles in the order they were created. */
    List<Role> findAll();

    /** Whether a stored role already has this name. */
    boolean existsByName(String name);

    /** Whether a stored role other than {@code roleId} already has this name. */
    boolean existsByNameExcluding(String name, String roleId);

    /**
     * Stores a new custom role.
     *
     * @throws com.opik.enterprise.workspace.domain.role.RoleNameTakenException when another role got the name first
     */
    void add(Role role);

    /**
     * Stores a custom role's new name, description, base role and adjustments in place of the old.
     *
     * @throws com.opik.enterprise.workspace.domain.role.RoleNameTakenException when another role got the name first
     */
    void replace(Role role);

    /**
     * Deletes a custom role and its adjustments.
     *
     * @throws com.opik.enterprise.workspace.domain.role.RoleInUseException when a member was given it meanwhile
     */
    void remove(Role role);
}
