package com.opik.enterprise.workspace.south.adapter;

import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** The custom roles in {@code workspace_role} and the names each adds to or removes from its base role. */
@Mapper
interface RoleMapper {

    @Select("SELECT id, name, base_role_id, description FROM workspace_role WHERE kind = 'CUSTOM'"
            + " ORDER BY created_at, name")
    List<CustomRoleRow> findCustom();

    @Select("SELECT id, name, base_role_id, description FROM workspace_role WHERE kind = 'CUSTOM' AND id = #{id}")
    List<CustomRoleRow> findCustomById(@Param("id") String id);

    @Select("SELECT role_id, permission, adjustment FROM workspace_role_adjustment")
    List<AdjustmentRow> findAdjustments();

    @Select("SELECT role_id, permission, adjustment FROM workspace_role_adjustment WHERE role_id = #{roleId}")
    List<AdjustmentRow> findAdjustmentsOf(@Param("roleId") String roleId);

    @Select("SELECT COUNT(*) > 0 FROM workspace_role WHERE name = #{name}")
    boolean existsByName(@Param("name") String name);

    @Select("SELECT COUNT(*) > 0 FROM workspace_role WHERE name = #{name} AND id <> #{id}")
    boolean existsByNameExcluding(@Param("name") String name, @Param("id") String id);

    @Insert("INSERT INTO workspace_role (id, name, kind, base_role_id, description)"
            + " VALUES (#{id}, #{name}, 'CUSTOM', #{baseRoleId}, #{description})")
    void insertCustom(CustomRoleRow row);

    @Insert("INSERT INTO workspace_role_adjustment (role_id, permission, adjustment)"
            + " VALUES (#{roleId}, #{permission}, #{adjustment})")
    void insertAdjustment(AdjustmentRow row);

    @Update("UPDATE workspace_role SET name = #{name}, base_role_id = #{baseRoleId}, description = #{description}"
            + " WHERE id = #{id} AND kind = 'CUSTOM'")
    void updateCustom(CustomRoleRow row);

    @Delete("DELETE FROM workspace_role_adjustment WHERE role_id = #{roleId}")
    void deleteAdjustmentsOf(@Param("roleId") String roleId);

    @Delete("DELETE FROM workspace_role WHERE id = #{id} AND kind = 'CUSTOM'")
    void deleteCustom(@Param("id") String id);

    record CustomRoleRow(String id, String name, String baseRoleId, String description) {
    }

    /** {@code adjustment} is {@code ADDED} or {@code REMOVED}. */
    record AdjustmentRow(String roleId, String permission, String adjustment) {
    }
}
