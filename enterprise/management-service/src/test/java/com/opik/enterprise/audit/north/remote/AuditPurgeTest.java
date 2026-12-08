package com.opik.enterprise.audit.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.pl.AuditAction;
import com.opik.enterprise.audit.pl.AuditResult;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-AUD-03 AC-5: with records kept 90 days, the daily purge clears a record of 91 days ago, so it is neither listed
 * nor exported, and leaves the records of the last 90 days alone. "Today" is 2026-12-02 10:00 in Beijing.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import({MySqlTestcontainer.class, AuditRecordsQueryTest.FixedClock.class})
class AuditPurgeTest {

    static final String RECORDS = "/enterprise-api/audit-records";
    static final String EXPORT = "/enterprise-api/audit-records/export";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    AuditAppService audit;

    @Autowired
    AuditPurge purge;

    AuditScenario scenario;
    String zhangWei;

    @BeforeEach
    void seed() throws Exception {
        scenario = new AuditScenario(mockMvc, jdbc, identity, audit);
        scenario.reset();
        zhangWei = scenario.signIn("zhang.wei", "张伟", "AI 平台部");
        call(zhangWei, put("/enterprise-api/settings/audit-retention").contentType(MediaType.APPLICATION_JSON)
                .content("{\"retentionDays\":90}")).andExpect(status().isOk());
        scenario.forgetRecords();
        record("2026-09-02T09:59:59", "91 天前");
        record("2026-09-03T10:00:00", "90 天前");
        record("2026-09-04T08:00:00", "89 天前");
        record("2026-12-02T09:00:00", "今天");
    }

    @Test
    void ac5TheRecordOf91DaysAgoIsNeitherListedNorExportedAfterThePurge() throws Exception {
        purge.purgeDaily();

        call(zhangWei, get(RECORDS))
                .andExpect(jsonPath("$.records[*].detail").value(contains("今天", "89 天前", "90 天前")));
        String csv = call(zhangWei, get(EXPORT)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        List<List<String>> rows = CsvRows.of(csv);
        assertThat(rows.subList(1, rows.size())).extracting(row -> row.get(6))
                .containsExactly("今天", "89 天前", "90 天前");
    }

    @Test
    void ac5WithTheDefault180DaysNothingOfTheLast180DaysIsCleared() throws Exception {
        jdbc.update("DELETE FROM audit_setting");

        purge.purgeDaily();

        call(zhangWei, get(RECORDS)).andExpect(jsonPath("$.records[*].detail")
                .value(contains("今天", "89 天前", "90 天前", "91 天前")));
    }

    void record(String beijingTime, String detail) {
        scenario.sample(beijingTime, "zhang.wei", "张伟", AuditAction.WORKSPACE_ARCHIVED, "risk-llm-eval", null, detail,
                "10.20.1.8", AuditResult.SUCCESS);
    }

    ResultActions call(String session, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.cookie(new Cookie("sessionToken", session)));
    }
}
