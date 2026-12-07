package com.opik.enterprise.workspace.south.adapter;

import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
interface WorkspaceMapper {

    @Select("SELECT id, name, status FROM workspace WHERE name = #{name}")
    Optional<WorkspaceRow> findByName(@Param("name") String name);

    @Select("SELECT account, role_id FROM workspace_member WHERE workspace_id = #{workspaceId}")
    List<MemberRow> findMembers(@Param("workspaceId") String workspaceId);

    @Select("SELECT id FROM workspace_role WHERE id = #{id}")
    Optional<String> findRoleId(@Param("id") String id);

    record WorkspaceRow(String id, String name, String status) {
    }

    record MemberRow(String account, String roleId) {
    }
}
