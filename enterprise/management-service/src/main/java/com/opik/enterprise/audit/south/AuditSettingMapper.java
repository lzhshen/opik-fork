package com.opik.enterprise.audit.south;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/** The {@code audit_setting} table: the one row holding how long records are kept. */
@Mapper
public interface AuditSettingMapper {

    /** The days records are kept; null while nobody has changed the default. */
    @Select("SELECT retention_days FROM audit_setting WHERE id = 1")
    Integer findRetentionDays();

    @Insert("INSERT INTO audit_setting (id, retention_days) VALUES (1, #{days})"
            + " ON DUPLICATE KEY UPDATE retention_days = #{days}")
    void saveRetentionDays(int days);
}
