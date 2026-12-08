package com.opik.enterprise.audit.south;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** The {@code audit_record} table: insert and read; the only delete is the retention purge's, by age. */
@Mapper
public interface AuditRecordMapper {

    @Insert("INSERT INTO audit_record (occurred_at, actor_account, actor_name, category, action, target,"
            + " workspace_name, detail, source_ip, succeeded) VALUES (#{occurredAt}, #{actorAccount}, #{actorName},"
            + " #{category}, #{action}, #{target}, #{workspaceName}, #{detail}, #{sourceIp}, #{succeeded})")
    void insert(AuditRecordRow row);

    /** Clears the records that happened before {@code cutoff}; there is no way to delete one record by its id. */
    @Delete("DELETE FROM audit_record WHERE occurred_at < #{cutoff}")
    int deleteOccurredBefore(Instant cutoff);

    @Select("SELECT seq, occurred_at, actor_account, actor_name, category, action, target, workspace_name, detail,"
            + " source_ip, succeeded FROM audit_record ORDER BY seq DESC")
    List<AuditRecordRow> findAll();

    /** The workspace's records, newest first; at most {@code limit} of them when it is not null. */
    @Select("<script>SELECT seq, occurred_at, actor_account, actor_name, category, action, target, workspace_name,"
            + " detail, source_ip, succeeded FROM audit_record WHERE workspace_name = #{workspaceName}"
            + " ORDER BY occurred_at DESC, seq DESC<if test='limit != null'> LIMIT #{limit}</if></script>")
    List<AuditRecordRow> findByWorkspace(@Param("workspaceName") String workspaceName, @Param("limit") Integer limit);

    @Select("<script>SELECT seq, occurred_at, actor_account, actor_name, category, action, target, workspace_name,"
            + " detail, source_ip, succeeded FROM audit_record <where>"
            + "<if test='category != null'> AND category = #{category}</if>"
            + "<if test='workspaceName != null'> AND workspace_name = #{workspaceName}</if>"
            + "<if test='succeeded != null'> AND succeeded = #{succeeded}</if>"
            + "<if test='since != null'> AND occurred_at &gt;= #{since}</if>"
            + "<if test='keywordPattern != null'> AND (actor_name LIKE #{keywordPattern} ESCAPE '!'"
            + " OR actor_account LIKE #{keywordPattern} ESCAPE '!' OR target LIKE #{keywordPattern} ESCAPE '!'"
            + " OR detail LIKE #{keywordPattern} ESCAPE '!'"
            + "<if test='!actionsNamedByKeyword.isEmpty()'> OR action IN"
            + "<foreach item='action' collection='actionsNamedByKeyword' open='(' separator=',' close=')'>#{action}"
            + "</foreach></if>)</if>"
            + "</where> ORDER BY occurred_at DESC, seq DESC</script>")
    List<AuditRecordRow> search(Criteria criteria);

    /**
     * A search; null fields match anything. {@code since} is inclusive. {@code keywordPattern} is a LIKE pattern escaped with {@code !};
     * {@code actionsNamedByKeyword} are the action codes whose names contain the keyword.
     */
    record Criteria(String category, String workspaceName, Boolean succeeded, Instant since, String keywordPattern,
            List<String> actionsNamedByKeyword) {
    }

    /** One row; {@code seq} is null until the database numbers it. */
    record AuditRecordRow(Long seq, Instant occurredAt, String actorAccount, String actorName, String category,
            String action, String target, String workspaceName, String detail, String sourceIp, boolean succeeded) {
    }
}
