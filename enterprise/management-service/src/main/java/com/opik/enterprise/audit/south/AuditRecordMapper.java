package com.opik.enterprise.audit.south;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/** The {@code audit_record} table: insert and read only. */
@Mapper
public interface AuditRecordMapper {

    @Insert("INSERT INTO audit_record (occurred_at, actor_account, actor_name, category, action, target,"
            + " workspace_name, detail, source_ip, succeeded) VALUES (#{occurredAt}, #{actorAccount}, #{actorName},"
            + " #{category}, #{action}, #{target}, #{workspaceName}, #{detail}, #{sourceIp}, #{succeeded})")
    void insert(AuditRecordRow row);

    @Select("SELECT seq, occurred_at, actor_account, actor_name, category, action, target, workspace_name, detail,"
            + " source_ip, succeeded FROM audit_record ORDER BY seq DESC")
    List<AuditRecordRow> findAll();

    @Select("SELECT seq, occurred_at, actor_account, actor_name, category, action, target, workspace_name, detail,"
            + " source_ip, succeeded FROM audit_record ORDER BY occurred_at DESC, seq DESC")
    List<AuditRecordRow> search();

    /** One row; {@code seq} is null until the database numbers it. */
    record AuditRecordRow(Long seq, Instant occurredAt, String actorAccount, String actorName, String category,
            String action, String target, String workspaceName, String detail, String sourceIp, boolean succeeded) {
    }
}
