package com.opik.enterprise.workspace.south.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.domain.role.RoleInUseException;
import com.opik.enterprise.workspace.domain.role.RoleNameTakenException;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * US-ROLE-03 design §3.2.6: when two saves race past the application service's checks, MySQL still keeps the roles
 * consistent — the unique role name and the membership-to-role foreign key — and the store reports it as the same
 * refusal the service gives. Real MySQL through the {@link RoleRepository} port.
 */
@SpringBootTest
@Import(MySqlTestcontainer.class)
class RoleRepositoryContractTest {

    @Autowired
    RoleRepository roles;

    @Autowired
    JdbcTemplate jdbc;

    Role evaluator;

    @BeforeEach
    void seed() {
        cleanUp();
        evaluator = Role.defineCustom(UUID.randomUUID().toString(), "评测员", null, Role.ANNOTATE_ID,
                Set.of(Permission.DATASET_VIEW, Permission.EXPERIMENT_VIEW, Permission.PROMPT_VIEW), Set.of());
        roles.add(evaluator);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM workspace_member WHERE role_id IN "
                + "(SELECT id FROM workspace_role WHERE kind = 'CUSTOM')");
        jdbc.update("DELETE FROM workspace WHERE name = 'role-contract-ws'");
        jdbc.update("DELETE FROM workspace_role WHERE kind = 'CUSTOM'");
    }

    @Test
    void removingARoleSomeoneWasJustGivenIsRefusedAndTheRoleStays() {
        String workspaceId = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO workspace (id, name, status, created_at) VALUES (?, 'role-contract-ws', 'ACTIVE',"
                + " NOW(3))", workspaceId);
        jdbc.update("INSERT INTO workspace_member (workspace_id, account, role_id) VALUES (?, 'lin.yue', ?)",
                workspaceId, evaluator.id());

        assertThatThrownBy(() -> roles.remove(evaluator)).isInstanceOf(RoleInUseException.class);

        assertThat(roles.findById(evaluator.id())).isPresent();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM workspace_role_adjustment WHERE role_id = ?",
                Integer.class, evaluator.id())).isEqualTo(3);
    }

    @Test
    void renamingToAnotherCustomRolesNameIsRefusedAndTheNameStays() {
        roles.add(Role.defineCustom(UUID.randomUUID().toString(), "复核员", null, Role.READ_ID, Set.of(), Set.of()));

        assertThatThrownBy(() -> roles.replace(
                evaluator.revise("复核员", null, Role.ANNOTATE_ID, evaluator.added(), Set.of())))
                .isInstanceOf(RoleNameTakenException.class);

        assertThat(roles.findById(evaluator.id())).get().extracting(Role::name).isEqualTo("评测员");
    }

    @Test
    void removingARoleNobodyHoldsTakesItsAdjustmentsWithIt() {
        roles.remove(evaluator);

        assertThat(roles.findById(evaluator.id())).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM workspace_role_adjustment WHERE role_id = ?",
                Integer.class, evaluator.id())).isZero();
    }
}
