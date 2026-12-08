package com.opik.enterprise.workspace.north.local;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.opik.enterprise.workspace.domain.Requirement;
import com.opik.enterprise.workspace.domain.Subject;
import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.domain.serviceaccount.IssuedKey;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccount;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRole;
import com.opik.enterprise.workspace.domain.workspace.Workspace;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceName;
import com.opik.enterprise.workspace.domain.workspace.WorkspaceStatus;
import com.opik.enterprise.workspace.pl.CallbackAuthorization;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import com.opik.enterprise.workspace.south.port.ServiceAccountRepository;
import com.opik.enterprise.workspace.south.port.WorkspaceRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

/**
 * Design §3.2.3/§3.2.4: "last used" is only a statistic. When writing it fails, the key's call is still allowed, with
 * the operator and workspace Opik needs. Only the south ports are replaced: the store refuses the one column write.
 */
class AccessAppServiceKeyUseTest {

    /** The roles store holding only the four built-in roles. */
    private static final RoleRepository BUILT_IN_ROLES = new RoleRepository() {
        @Override
        public Optional<Role> findById(String roleId) {
            return Role.builtIn(roleId);
        }

        @Override
        public List<Role> findAll() {
            return Role.builtIns();
        }

        @Override
        public boolean existsByName(String name) {
            return Role.builtIns().stream().anyMatch(role -> role.name().equals(name));
        }

        @Override
        public boolean existsByNameExcluding(String name, String roleId) {
            return existsByName(name);
        }

        @Override
        public void add(Role role) {
            throw new UnsupportedOperationException("read-only roles store");
        }

        @Override
        public void replace(Role role) {
            throw new UnsupportedOperationException("read-only roles store");
        }

        @Override
        public void remove(Role role) {
            throw new UnsupportedOperationException("read-only roles store");
        }
    };

    private static final Instant NOW = Instant.parse("2026-12-07T09:00:00Z");

    @Test
    void anAllowedKeyCallIsStillAllowedWhenItsLastUseCannotBeWritten() {
        Workspace rd = Workspace.of("ws-rd", WorkspaceName.of("rd-agent-platform"), WorkspaceStatus.ACTIVE,
                Instant.EPOCH, List.of());
        IssuedKey issued = ServiceAccount.createActive("sa-support", "ws-rd", true, "support-agent-prod",
                ServiceAccountRole.READ, "客服 Agent 线上服务运行时读取提示词", "zhang.wei", NOW, "k-1");
        WorkspaceRepository workspaces = mock(WorkspaceRepository.class);
        when(workspaces.findByName("rd-agent-platform")).thenReturn(Optional.of(rd));
        ServiceAccountRepository serviceAccounts = mock(ServiceAccountRepository.class);
        when(serviceAccounts.findByKeyDigest(anyString())).thenReturn(Optional.of(issued.serviceAccount()));
        doThrow(new DataAccessResourceFailureException("database unavailable"))
                .when(serviceAccounts).recordKeyUsed(anyString(), any(), any());
        AccessAppService access = new AccessAppService(token -> Subject.unauthenticated(), workspaces,
                serviceAccounts, BUILT_IN_ROLES, event -> { }, Clock.fixed(NOW, ZoneOffset.UTC));

        CallbackAuthorization authorization = access.authorizeApiKey(issued.secret(), "rd-agent-platform",
                "/v1/private/prompts", Requirement.permissions(Set.of(Permission.PROMPT_VIEW)), "10.20.3.17");

        assertThat(authorization.outcome()).isEqualTo(CallbackAuthorization.Outcome.ALLOWED);
        assertThat(authorization.account()).isEqualTo("support-agent-prod");
        assertThat(authorization.workspaceId()).isEqualTo("ws-rd");
        assertThat(authorization.workspaceName()).isEqualTo("rd-agent-platform");
    }
}
