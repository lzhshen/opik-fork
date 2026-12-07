package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.Requirement;
import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccount;
import com.opik.enterprise.workspace.pl.ServiceAccountItem;
import com.opik.enterprise.workspace.south.port.MemberProfiles;
import com.opik.enterprise.workspace.south.port.MemberProfiles.MemberProfile;
import com.opik.enterprise.workspace.south.port.ServiceAccountRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A workspace's service accounts (US-SA-01): listing, applying, withdrawing; only for {@code service_account_manage}. */
@Service
public class ServiceAccountAppService {

    private static final Requirement MANAGE_SERVICE_ACCOUNTS =
            Requirement.permissions(Set.of(Permission.SERVICE_ACCOUNT_MANAGE));

    private final WorkspaceGate gate;
    private final ServiceAccountRepository serviceAccounts;
    private final MemberProfiles profiles;

    ServiceAccountAppService(WorkspaceGate gate, ServiceAccountRepository serviceAccounts, MemberProfiles profiles) {
        this.gate = gate;
        this.serviceAccounts = serviceAccounts;
        this.profiles = profiles;
    }

    /** {@code listServiceAccounts}: the workspace's service accounts, oldest first. */
    @Transactional(readOnly = true)
    public Guarded<List<ServiceAccountItem>> listServiceAccounts(String sessionToken, String workspaceName) {
        return gate.inWorkspace(sessionToken, workspaceName, MANAGE_SERVICE_ACCOUNTS,
                (subject, workspace) -> itemsOf(serviceAccounts.findByWorkspace(workspace.id()),
                        Map.of(workspace.id(), workspace.name().value())));
    }

    private List<ServiceAccountItem> itemsOf(List<ServiceAccount> accounts, Map<String, String> workspaceNames) {
        Map<String, MemberProfile> requesters = profiles.of(
                accounts.stream().map(ServiceAccount::requestedBy).distinct().toList());
        return accounts.stream().map(account -> {
            MemberProfile requester = requesters.get(account.requestedBy());
            return new ServiceAccountItem(account.id(), account.name(), workspaceNames.get(account.workspaceId()),
                    account.role().roleId(), account.role().roleName(), account.purpose(), account.keyCount(),
                    account.lastUsedAt().orElse(null), account.status().name(), account.requestedBy(),
                    requester == null || requester.name() == null ? account.requestedBy() : requester.name());
        }).toList();
    }
}
