package com.opik.enterprise.workspace.south.adapter;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
interface ServiceAccountMapper {

    @Select("SELECT id, workspace_id, name, role_id, purpose, status, requested_by, created_at FROM service_account"
            + " WHERE workspace_id = #{workspaceId} ORDER BY created_at, name")
    List<ServiceAccountRow> findByWorkspace(@Param("workspaceId") String workspaceId);

    @Select("SELECT id, workspace_id, name, role_id, purpose, status, requested_by, created_at FROM service_account"
            + " ORDER BY status <> 'PENDING_APPROVAL', created_at, name")
    List<ServiceAccountRow> findAll();

    @Select("SELECT id, workspace_id, name, role_id, purpose, status, requested_by, created_at FROM service_account"
            + " WHERE workspace_id = #{workspaceId} AND id = #{id}")
    Optional<ServiceAccountRow> findInWorkspace(@Param("workspaceId") String workspaceId, @Param("id") String id);

    @Select("SELECT id, workspace_id, name, role_id, purpose, status, requested_by, created_at FROM service_account"
            + " WHERE id = #{id}")
    Optional<ServiceAccountRow> findById(@Param("id") String id);

    @Select("SELECT a.id, a.workspace_id, a.name, a.role_id, a.purpose, a.status, a.requested_by, a.created_at"
            + " FROM service_account a JOIN service_account_api_key k ON k.service_account_id = a.id"
            + " WHERE k.secret_hash = #{secretHash}")
    Optional<ServiceAccountRow> findByKeyDigest(@Param("secretHash") String secretHash);

    @Select("SELECT COUNT(*) FROM service_account a JOIN workspace w ON w.id = a.workspace_id"
            + " WHERE a.status = 'ACTIVE' AND w.status = 'ACTIVE'")
    int countActiveInActiveWorkspaces();

    @Select("SELECT COUNT(*) FROM service_account WHERE status = 'PENDING_APPROVAL'")
    int countPendingApproval();

    @Select("SELECT id, prefix, secret_hash, created_at, last_used_at FROM service_account_api_key"
            + " WHERE service_account_id = #{serviceAccountId} ORDER BY created_at, prefix")
    List<ApiKeyRow> findKeys(@Param("serviceAccountId") String serviceAccountId);

    @Select("SELECT COUNT(*) > 0 FROM service_account WHERE workspace_id = #{workspaceId} AND name = #{name}")
    boolean nameTaken(@Param("workspaceId") String workspaceId, @Param("name") String name);

    @Insert("INSERT INTO service_account (id, workspace_id, name, role_id, purpose, status, requested_by, created_at)"
            + " VALUES (#{id}, #{workspaceId}, #{name}, #{roleId}, #{purpose}, #{status}, #{requestedBy}, #{createdAt})")
    void insert(ServiceAccountRow serviceAccount);

    @Insert("INSERT INTO service_account_api_key (id, service_account_id, prefix, secret_hash, created_at, last_used_at)"
            + " VALUES (#{key.id}, #{serviceAccountId}, #{key.prefix}, #{key.secretHash}, #{key.createdAt},"
            + " #{key.lastUsedAt})")
    void insertKey(@Param("serviceAccountId") String serviceAccountId, @Param("key") ApiKeyRow key);

    @Update("UPDATE service_account SET status = #{status} WHERE id = #{id}")
    int updateStatus(@Param("id") String id, @Param("status") String status);

    @Update("UPDATE service_account_api_key SET last_used_at = #{usedAt} WHERE id = #{keyId}"
            + " AND (last_used_at IS NULL OR last_used_at < #{notAfter})")
    int updateKeyLastUsed(@Param("keyId") String keyId, @Param("usedAt") Instant usedAt,
            @Param("notAfter") Instant notAfter);

    @Delete("DELETE FROM service_account_api_key WHERE service_account_id = #{serviceAccountId} AND id = #{keyId}")
    void deleteKey(@Param("serviceAccountId") String serviceAccountId, @Param("keyId") String keyId);

    @Delete("DELETE FROM service_account_api_key WHERE service_account_id = #{id}")
    void deleteKeys(@Param("id") String id);

    @Delete("DELETE FROM service_account WHERE id = #{id}")
    void delete(@Param("id") String id);

    @Insert("INSERT IGNORE INTO revoked_api_key (secret_hash, service_account_name, revoked_at)"
            + " VALUES (#{secretHash}, #{serviceAccountName}, NOW(3))")
    void rememberDeletedKey(@Param("secretHash") String secretHash,
            @Param("serviceAccountName") String serviceAccountName);

    @Select("SELECT service_account_name FROM revoked_api_key WHERE secret_hash = #{secretHash}")
    Optional<String> findDeletedKeyHolder(@Param("secretHash") String secretHash);

    record ServiceAccountRow(String id, String workspaceId, String name, String roleId, String purpose,
            String status, String requestedBy, Instant createdAt) {
    }

    record ApiKeyRow(String id, String prefix, String secretHash, Instant createdAt, Instant lastUsedAt) {
    }
}
