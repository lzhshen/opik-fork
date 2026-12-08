package com.opik.enterprise.workspace.south.adapter;

import com.opik.enterprise.workspace.domain.serviceaccount.ApiKey;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccount;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountRole;
import com.opik.enterprise.workspace.domain.serviceaccount.ServiceAccountStatus;
import com.opik.enterprise.workspace.south.port.ServiceAccountNameTakenException;
import com.opik.enterprise.workspace.south.port.ServiceAccountNotFoundException;
import com.opik.enterprise.workspace.south.port.ServiceAccountRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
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
    public List<ServiceAccount> findAll() {
        return mapper.findAll().stream().map(this::rebuild).toList();
    }

    @Override
    public Optional<ServiceAccount> findInWorkspace(String workspaceId, String id) {
        return mapper.findInWorkspace(workspaceId, id).map(this::rebuild);
    }

    @Override
    public int countActiveInUsableWorkspaces() {
        return mapper.countActiveInActiveWorkspaces();
    }

    @Override
    public int countPendingApproval() {
        return mapper.countPendingApproval();
    }

    @Override
    public Optional<ServiceAccount> findById(String id) {
        return mapper.findById(id).map(this::rebuild);
    }

    @Override
    public Optional<ServiceAccount> findByKeyDigest(String secretHash) {
        return mapper.findByKeyDigest(secretHash).map(this::rebuild);
    }

    @Override
    public boolean nameTaken(String workspaceId, String name) {
        return mapper.nameTaken(workspaceId, name);
    }

    @Override
    public void add(ServiceAccount serviceAccount) {
        try {
            mapper.insert(new ServiceAccountMapper.ServiceAccountRow(serviceAccount.id(),
                    serviceAccount.workspaceId(), serviceAccount.name(), serviceAccount.role().roleId(),
                    serviceAccount.purpose(), serviceAccount.status().name(), serviceAccount.requestedBy(),
                    serviceAccount.createdAt()));
        } catch (DuplicateKeyException e) {
            throw new ServiceAccountNameTakenException(serviceAccount.name(), e);
        }
        serviceAccount.keys().forEach(key -> addKey(serviceAccount, key));
    }

    @Override
    public void saveStatus(ServiceAccount serviceAccount) {
        if (mapper.updateStatus(serviceAccount.id(), serviceAccount.status().name()) == 0) {
            throw new ServiceAccountNotFoundException(serviceAccount.id());
        }
    }

    @Override
    public void addKey(ServiceAccount serviceAccount, ApiKey key) {
        mapper.insertKey(serviceAccount.id(), new ServiceAccountMapper.ApiKeyRow(key.id(), key.prefix(),
                key.secretHash(), key.createdAt(), key.lastUsedAt()));
    }

    @Override
    public void recordKeyUsed(String keyId, Instant usedAt, Instant notAfter) {
        mapper.updateKeyLastUsed(keyId, usedAt, notAfter);
    }

    @Override
    public void removeKey(ServiceAccount serviceAccount, ApiKey key) {
        mapper.rememberDeletedKey(key.secretHash(), serviceAccount.name());
        mapper.deleteKey(serviceAccount.id(), key.id());
    }

    @Override
    public void remove(ServiceAccount serviceAccount) {
        serviceAccount.keys().forEach(key -> mapper.rememberDeletedKey(key.secretHash(), serviceAccount.name()));
        mapper.deleteKeys(serviceAccount.id());
        mapper.delete(serviceAccount.id());
    }

    @Override
    public Optional<String> findDeletedKeyHolder(String secretHash) {
        return mapper.findDeletedKeyHolder(secretHash);
    }

    private ServiceAccount rebuild(ServiceAccountMapper.ServiceAccountRow row) {
        return ServiceAccount.of(row.id(), row.workspaceId(), row.name(), ServiceAccountRole.of(row.roleId()),
                row.purpose(), ServiceAccountStatus.valueOf(row.status()), row.requestedBy(), row.createdAt(),
                mapper.findKeys(row.id()).stream()
                        .map(key -> new ApiKey(key.id(), key.prefix(), key.secretHash(), key.createdAt(), key.lastUsedAt()))
                        .toList());
    }
}
