package com.opik.enterprise.workspace.south.adapter;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
interface WorkspaceMapper {

    @Select("SELECT id, name, status FROM workspace WHERE name = #{name}")
    Optional<WorkspaceRow> findByName(@Param("name") String name);

    @Select("SELECT name FROM workspace WHERE status = 'ACTIVE' ORDER BY created_at, name")
    List<String> findActiveNames();

    @Select("SELECT w.name FROM workspace w JOIN workspace_member m ON m.workspace_id = w.id "
            + "WHERE m.account = #{account} AND w.status = 'ACTIVE' ORDER BY w.created_at, w.name")
    List<String> findActiveNamesWithMember(@Param("account") String account);

    /** In the order people joined; on the same moment Manage first, then Write, Annotate, Read. */
    @Select("SELECT account, role_id, joined_at FROM workspace_member WHERE workspace_id = #{workspaceId}"
            + " ORDER BY joined_at, FIELD(role_id, 'manage', 'write', 'annotate', 'read'), account")
    List<MemberRow> findMembers(@Param("workspaceId") String workspaceId);

    @Select("SELECT id FROM workspace_role WHERE id = #{id}")
    Optional<String> findRoleId(@Param("id") String id);

    record WorkspaceRow(String id, String name, String status) {
    }

    record MemberRow(String account, String roleId, Instant joinedAt) {
    }
}
