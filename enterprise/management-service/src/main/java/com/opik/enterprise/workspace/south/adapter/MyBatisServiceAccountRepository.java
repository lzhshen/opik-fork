package com.opik.enterprise.workspace.south.adapter;

import com.opik.enterprise.workspace.domain.serviceaccount.ApiKey;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccount;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRole;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountStatus;
import com.opik.enterprise.workspace.south.port.ServiceAccountRepository;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
class MyBatisServiceAccountRepository implements ServiceAccountRepository {

    private final ServiceAccountMapper mapper;

    MyBatisServiceAccountRepository(ServiceAccountMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<ServiceAccount> findByWorkspace(String workspaceId) {
        return mapper.findByWorkspace(workspaceId).stream().map(this::rebuild).toList();
    }

    @Override
    public void add(ServiceAccount serviceAccount) {
        mapper.insert(new ServiceAccountMapper.ServiceAccountRow(serviceAccount.id(), serviceAccount.workspaceId(),
                serviceAccount.name(), serviceAccount.role().roleId(), serviceAccount.purpose(),
                serviceAccount.status().name(), serviceAccount.requestedBy(), serviceAccount.createdAt()));
    }

    private ServiceAccount rebuild(ServiceAccountMapper.ServiceAccountRow row) {
        return ServiceAccount.of(row.id(), row.workspaceId(), row.name(), ServiceAccountRole.of(row.roleId()),
                row.purpose(), ServiceAccountStatus.valueOf(row.status()), row.requestedBy(), row.createdAt(),
                mapper.findKeys(row.id()).stream()
                        .map(key -> new ApiKey(key.id(), key.prefix(), key.createdAt(), key.lastUsedAt()))
                        .toList());
    }
}
