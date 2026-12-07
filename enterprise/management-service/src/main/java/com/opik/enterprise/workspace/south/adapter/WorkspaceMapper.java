package com.opik.enterprise.workspace.south.adapter;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
interface WorkspaceMapper {

    @Select("SELECT id, name, status, created_at, archived_at FROM workspace WHERE name = #{name}")
    Optional<WorkspaceRow> findByName(@Param("name") String name);

    @Select("SELECT id, name, status, created_at, archived_at FROM workspace WHERE id = #{id}")
    Optional<WorkspaceRow> findById(@Param("id") String id);

    @Select("SELECT id, name, status, created_at, archived_at FROM workspace"
            + " ORDER BY status = 'ARCHIVED', created_at, name")
    List<WorkspaceRow> findAll();

    @Select("SELECT COUNT(*) FROM workspace WHERE status = 'ACTIVE' AND id <> #{id}")
    long countOtherActive(@Param("id") String id);

    @Update("UPDATE workspace SET status = #{status}, archived_at = #{archivedAt} WHERE id = #{id}")
    void updateStatus(@Param("id") String id, @Param("status") String status, @Param("archivedAt") Instant archivedAt);

    @Select("SELECT name FROM workspace WHERE status = 'ACTIVE' ORDER BY created_at, name")
    List<String> findActiveNames();

    @Select("SELECT w.name, r.name AS role_name FROM workspace w "
            + "JOIN workspace_member m ON m.workspace_id = w.id JOIN workspace_role r ON r.id = m.role_id "
            + "WHERE m.account = #{account} AND w.status = 'ACTIVE' ORDER BY w.created_at, w.name")
    List<MembershipRow> findActiveWithRoleOf(@Param("account") String account);

    /** For each of these accounts that is a member anywhere, in how many non-archived workspaces. */
    @Select({"<script>",
            "SELECT m.account, COUNT(*) AS workspaces FROM workspace_member m",
            "JOIN workspace w ON w.id = m.workspace_id",
            "WHERE w.status = 'ACTIVE' AND m.account IN",
            "<foreach item='account' collection='accounts' open='(' separator=',' close=')'>#{account}</foreach>",
            "GROUP BY m.account",
            "</script>"})
    List<WorkspaceCountRow> countActiveWorkspacesOf(@Param("accounts") Collection<String> accounts);

    /** In the order people joined; on the same moment Manage first, then Write, Annotate, Read. */
    @Select("SELECT account, role_id, joined_at FROM workspace_member WHERE workspace_id = #{workspaceId}"
            + " ORDER BY joined_at, FIELD(role_id, 'manage', 'write', 'annotate', 'read'), account")
    List<MemberRow> findMembers(@Param("workspaceId") String workspaceId);

    @Select("SELECT role_id, COUNT(*) AS members, COUNT(DISTINCT workspace_id) AS workspaces"
            + " FROM workspace_member GROUP BY role_id")
    List<RoleUsageRow> countRoleUsage();

    @Select("SELECT id FROM workspace_role WHERE id = #{id}")
    Optional<String> findRoleId(@Param("id") String id);

    @Insert("INSERT INTO workspace (id, name, status, created_at) VALUES (#{id}, #{name}, #{status}, #{createdAt})")
    void insertWorkspace(WorkspaceRow workspace);

    @Insert("INSERT INTO workspace_member (workspace_id, account, role_id, joined_at)"
            + " VALUES (#{workspaceId}, #{account}, #{roleId}, #{joinedAt})")
    void insertMember(@Param("workspaceId") String workspaceId, @Param("account") String account,
            @Param("roleId") String roleId, @Param("joinedAt") Instant joinedAt);

    /** A new member joins at {@code joinedAt}; an existing one only has the role changed. */
    @Insert("INSERT INTO workspace_member (workspace_id, account, role_id, joined_at)"
            + " VALUES (#{workspaceId}, #{account}, #{roleId}, #{joinedAt})"
            + " ON DUPLICATE KEY UPDATE role_id = VALUES(role_id)")
    void upsertMember(@Param("workspaceId") String workspaceId, @Param("account") String account,
            @Param("roleId") String roleId, @Param("joinedAt") Instant joinedAt);

    @Delete("DELETE FROM workspace_member WHERE workspace_id = #{workspaceId} AND account = #{account}")
    void deleteMember(@Param("workspaceId") String workspaceId, @Param("account") String account);

    record WorkspaceRow(String id, String name, String status, Instant createdAt, Instant archivedAt) {
    }

    record MemberRow(String account, String roleId, Instant joinedAt) {
    }

    record MembershipRow(String name, String roleName) {
    }

    record WorkspaceCountRow(String account, int workspaces) {
    }

    record RoleUsageRow(String roleId, int members, int workspaces) {
    }
}
