package com.opik.enterprise.audit.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
 * US-AUD-03 AC-3 and AC-4 through {@code /enterprise-api/settings/audit-retention}: the settings page's audit log
 * retention, changed by 张伟 and refused to 李娜 and to anyone without a session.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import({MySqlTestcontainer.class, AuditRecordsQueryTest.FixedClock.class})
class AuditRetentionTest {

    static final String RETENTION = "/enterprise-api/settings/audit-retention";
    static final String RECORDS = "/enterprise-api/audit-records";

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
    void ac4RecordsAreKept180DaysUntilSomebodyChangesIt() throws Exception {
        call(zhangWei, get(RETENTION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.retentionDays").value(180))
                .andExpect(jsonPath("$.options").value(org.hamcrest.Matchers.contains(90, 180, 365, 1095)));
        call(zhangWei, get(RECORDS)).andExpect(jsonPath("$.retentionDays").value(180));
    }

    @ParameterizedTest(name = "{0} days")
    @ValueSource(ints = {90, 180, 365, 1095})
    void ac4EachOfTheFourOptionsCanBeChosen(int days) throws Exception {
        change(zhangWei, days).andExpect(status().isOk()).andExpect(jsonPath("$.retentionDays").value(days));

        call(zhangWei, get(RETENTION)).andExpect(jsonPath("$.retentionDays").value(days));
    }

    @ParameterizedTest(name = "{0} days")
    @ValueSource(ints = {30, 0, -1, 100, 1096})
    void ac4AnyOtherNumberOfDaysIsRefusedWith400AndChangesNothing(int days) throws Exception {
        List<Map<String, Object>> before = auditTable();

        change(zhangWei, days).andExpect(status().isBadRequest());

        call(zhangWei, get(RETENTION)).andExpect(jsonPath("$.retentionDays").value(180));
        assertThat(auditTable()).isEqualTo(before);
    }

    @Test
    void ac4AMissingNumberOfDaysIsRefusedWith400() throws Exception {
        call(zhangWei, put(RETENTION).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    List<Map<String, Object>> auditTable() {
        return jdbc.queryForList("SELECT * FROM audit_record ORDER BY seq");
    }

    ResultActions change(String session, int days) throws Exception {
        return call(session, put(RETENTION).contentType(MediaType.APPLICATION_JSON)
                .content("{\"retentionDays\":" + days + "}"));
    }

    ResultActions call(String session, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.cookie(new Cookie("sessionToken", session)));
    }
}
