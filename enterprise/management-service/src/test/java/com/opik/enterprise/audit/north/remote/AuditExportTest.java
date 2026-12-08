package com.opik.enterprise.audit.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.pl.AuditAction;
import com.opik.enterprise.audit.pl.AuditResult;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-AUD-03 AC-1 and AC-2 through {@code GET /enterprise-api/audit-records/export}: fixtures.md's seven samples in
 * the real MySQL, "today" being 2026-12-02 in Beijing, exported by 张伟 and refused to 李娜.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import({MySqlTestcontainer.class, AuditRecordsQueryTest.FixedClock.class})
class AuditExportTest {

    static final String RECORDS = "/enterprise-api/audit-records";
    static final String EXPORT = "/enterprise-api/audit-records/export";
    static final List<String> COLUMNS = List.of("时间", "操作人", "类别", "操作", "对象", "工作区", "详情", "来源 IP",
            "结果", "记录编号");

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    AuditAppService audit;

    AuditScenario scenario;
    String zhangWei;
    String liNa;

    @BeforeEach
    void seed() {
        scenario = new AuditScenario(mockMvc, jdbc, identity, audit);
        scenario.reset();
        zhangWei = scenario.signIn("zhang.wei", "张伟", "AI 平台部");
        liNa = scenario.signIn("li.na", "李娜", "研发 · Agent 组");
        scenario.forgetRecords();
        scenario.appendSamples();
    }

    @Test
    void ac1TheFailedFilterDownloadsExactlyItsTwoRecordsWithAllTenColumns() throws Exception {
        String csv = export(zhangWei, get(EXPORT).param("result", "FAILURE").param("range", "30d")
                .param("zone", "Asia/Shanghai"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString(".csv")))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        List<List<String>> rows = CsvRows.of(csv);
        assertThat(rows.get(0)).containsExactlyElementsOf(COLUMNS);
        assertThat(rows).hasSize(3);
        assertThat(rows.get(1).subList(0, 9)).containsExactly("2026-12-01 16:02:13", "吴强", "登录认证", "登录失败",
                "", "", "原因：身份源拒绝", "10.20.7.31", "失败");
        assertThat(rows.get(2).subList(0, 9)).containsExactly("2026-12-01 11:05:27", "ci-regression-eval", "登录认证",
                "API Key 请求被拒绝", "", RD, "原因：使用了已删除的 Key", "10.30.8.15", "失败");
        assertThat(rows.get(1).get(9)).matches("AUD-\\d+");
        assertThat(rows.get(2).get(9)).matches("AUD-\\d+");
    }

    @Test
    void ac1CommasQuotesLineBreaksAndFormulasSurviveTheFile() throws Exception {
        scenario.forgetRecords();
        scenario.sample("2026-12-02T08:00:00", "zhang.wei", "张伟", AuditAction.WORKSPACE_CREATED, "=HYPERLINK(\"x\")",
                null, "首位管理者：孙浩, \"赵敏\"\n第二行", "10.20.1.8", AuditResult.SUCCESS);

        List<List<String>> rows = CsvRows.of(export(zhangWei, get(EXPORT)).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString(StandardCharsets.UTF_8));

        assertThat(rows).hasSize(2);
        assertThat(rows.get(1).get(4)).isEqualTo("'=HYPERLINK(\"x\")");
        assertThat(rows.get(1).get(6)).isEqualTo("首位管理者：孙浩, \"赵敏\"\n第二行");
    }

    @Test
    void ac1InEnglishTheColumnsAndNamesReadInEnglish() throws Exception {
        List<List<String>> rows = CsvRows.of(export(zhangWei, get(EXPORT).param("result", "FAILURE")
                .param("lang", "en")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));

        assertThat(rows.get(0)).containsExactly("Time", "Actor", "Category", "Action", "Target", "Workspace",
                "Details", "Source IP", "Result", "Record ID");
        assertThat(rows.get(1).subList(1, 4)).containsExactly("吴强", "Sign-in", "Sign-in failed");
        assertThat(rows.get(1).get(8)).isEqualTo("Failed");
    }

    @Test
    void ac2WithoutFiltersTheFileHoldsAsManyRecordsAsThePageCountsInTheLast30Days() throws Exception {
        scenario.sample("2026-11-02T23:59:59", "zhang.wei", "张伟", AuditAction.WORKSPACE_ARCHIVED, "risk-llm-eval",
                null, null, "10.20.1.8", AuditResult.SUCCESS);
        String json = export(zhangWei, get(RECORDS).param("range", "30d").param("zone", "Asia/Shanghai"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<String> listed = JsonPath.read(json, "$.records[*].recordCode");

        List<List<String>> rows = CsvRows.of(export(zhangWei, get(EXPORT).param("range", "30d")
                .param("zone", "Asia/Shanghai")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));

        assertThat(listed).hasSize(7);
        assertThat(rows.subList(1, rows.size())).extracting(row -> row.get(9)).containsExactlyElementsOf(listed);
    }

    @Test
    void ac1LiNaExportingDirectlyIsRefusedWith403AndGetsNoRecord() throws Exception {
        List<Map<String, Object>> before = auditTable();

        export(liNa, get(EXPORT))
                .andExpect(status().isForbidden())
                .andExpect(content().string(not(containsString("AUD-"))))
                .andExpect(content().string(not(containsString("10.20."))));

        assertThat(auditTable()).isEqualTo(before);
    }

    @Test
    void ac1WithoutALiveSessionTheExportAnswers401AndNothingChanges() throws Exception {
        List<Map<String, Object>> before = auditTable();

        mockMvc.perform(get(EXPORT)).andExpect(status().isUnauthorized())
                .andExpect(content().string(not(containsString("AUD-"))));

        assertThat(auditTable()).isEqualTo(before);
    }

    List<Map<String, Object>> auditTable() {
        return jdbc.queryForList("SELECT * FROM audit_record ORDER BY seq");
    }

    ResultActions export(String session, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.cookie(new Cookie("sessionToken", session)));
    }
}
