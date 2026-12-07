package com.opik.enterprise.usage.south;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** The usage table: one row per workspace per day. */
@Mapper
public interface DailyUsageMapper {

    @Select("SELECT DISTINCT usage_date FROM workspace_daily_usage WHERE usage_date BETWEEN #{from} AND #{to}")
    List<LocalDate> daysWithData(LocalDate from, LocalDate to);

    /** {@code rows} must not be empty; writing a day again replaces it. */
    @Insert("<script>INSERT INTO workspace_daily_usage (workspace_name, usage_date, span_count) VALUES"
            + " <foreach item='row' collection='rows' separator=','>"
            + "(#{row.workspace}, #{row.date}, #{row.spans})</foreach>"
            + " ON DUPLICATE KEY UPDATE span_count = VALUES(span_count)</script>")
    void save(@Param("rows") Collection<WorkspaceDaySpans> rows);

    @Select("SELECT usage_date AS date, SUM(span_count) AS spans FROM workspace_daily_usage"
            + " WHERE usage_date BETWEEN #{from} AND #{to} GROUP BY usage_date")
    List<DaySpans> spansPerDay(LocalDate from, LocalDate to);

    @Select("SELECT workspace_name AS workspace, SUM(span_count) AS spans FROM workspace_daily_usage"
            + " WHERE usage_date BETWEEN #{from} AND #{to} GROUP BY workspace_name"
            + " ORDER BY spans DESC, workspace_name")
    List<WorkspaceSpans> spansPerWorkspace(LocalDate from, LocalDate to);

    record DaySpans(LocalDate date, long spans) {
    }

    record WorkspaceSpans(String workspace, long spans) {
    }
}
