package com.opik.enterprise.audit.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.north.local.AuditEntry;
import com.opik.enterprise.audit.pl.AuditAction;
import com.opik.enterprise.audit.pl.AuditResult;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-AUD-02 through {@code GET /enterprise-api/audit-records}: fixtures.md's seven audit samples in the real MySQL,
 * "today" being 2026-12-02 in Beijing, asked for by 张伟 (platform admin) and refused to 李娜.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import({MySqlTestcontainer.class, AuditRecordsQueryTest.FixedClock.class})
class AuditRecordsQueryTest {

    static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");
    static final Instant NOW = at("2026-12-02T10:00:00");
    static final String RECORDS = "/enterprise-api/audit-records";

    static final String RAG_SEARCH_REQUESTED = "申请服务账号";
    static final String CHEN_JING_ROLE_CHANGED = "修改成员角色";
    static final String WU_QIANG_SIGN_IN_FAILED = "登录失败";
    static final String CI_KEY_REJECTED = "API Key 请求被拒绝";
    static final String EVALUATOR_ROLE_CREATED = "创建自定义角色";
    static final String RISK_WORKSPACE_CREATED = "创建工作区";
    static final String RETENTION_CHANGED = "修改平台设置";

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
        // fixtures.md's audit samples, appended oldest first as they happened.
        record("2026-11-18T18:30:00", "zhang.wei", "张伟", AuditAction.PLATFORM_SETTINGS_CHANGED, "审计日志保留期",
                null, "180 天", "10.20.1.8", AuditResult.SUCCESS);
        record("2026-11-20T09:00:00", "zhang.wei", "张伟", AuditAction.WORKSPACE_CREATED, "risk-llm-eval", null,
                "首位管理者：孙浩", "10.20.1.8", AuditResult.SUCCESS);
        record("2026-11-22T10:10:10", "zhang.wei", "张伟", AuditAction.CUSTOM_ROLE_CREATED, "评测员", null,
                "基于：标注", "10.20.1.8", AuditResult.SUCCESS);
        record("2026-12-01T11:05:27", null, "ci-regression-eval", AuditAction.API_KEY_REJECTED, null, RD,
                "原因：使用了已删除的 Key", "10.30.8.15", AuditResult.FAILURE);
        record("2026-12-01T16:02:13", "wu.qiang", "吴强", AuditAction.SIGN_IN_FAILED, null, null, "原因：身份源拒绝",
                "10.20.7.31", AuditResult.FAILURE);
        record("2026-12-01T17:20:41", "zhou.ting", "周婷", AuditAction.MEMBER_ROLE_CHANGED, "陈静（chen.jing）", CS,
                "只读 → 标注", "10.20.5.12", AuditResult.SUCCESS);
        record("2026-12-02T09:40:02", "li.na", "李娜", AuditAction.SERVICE_ACCOUNT_REQUESTED, "rag-search-prompts", RD,
                "角色：只读；用途：" + AuditScenario.RAG_SEARCH_PURPOSE, "10.20.3.24", AuditResult.SUCCESS);
    }

    @Test
    void ac1ZhangWeiSeesEveryRecordNewestFirstWithEveryColumnAndTheRetention() throws Exception {
        records(zhangWei, get(RECORDS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.retentionDays").value(180))
                .andExpect(jsonPath("$.records[*].action.zh").value(contains(RAG_SEARCH_REQUESTED,
                        CHEN_JING_ROLE_CHANGED, WU_QIANG_SIGN_IN_FAILED, CI_KEY_REJECTED, EVALUATOR_ROLE_CREATED,
                        RISK_WORKSPACE_CREATED, RETENTION_CHANGED)))
                .andExpect(jsonPath("$.records[0].recordCode").value(matchesPattern("AUD-\\d+")))
                .andExpect(jsonPath("$.records[0].occurredAt").value("2026-12-02T01:40:02Z"))
                .andExpect(jsonPath("$.records[0].actor").value("李娜"))
                .andExpect(jsonPath("$.records[0].actorAccount").value("li.na"))
                .andExpect(jsonPath("$.records[0].category").value("SERVICE_ACCOUNT"))
                .andExpect(jsonPath("$.records[0].action.code").value("SERVICE_ACCOUNT_REQUESTED"))
                .andExpect(jsonPath("$.records[0].action.en").value("Requested service account"))
                .andExpect(jsonPath("$.records[0].target").value("rag-search-prompts"))
                .andExpect(jsonPath("$.records[0].workspaceName").value(RD))
                .andExpect(jsonPath("$.records[0].detail").value("角色：只读；用途：" + AuditScenario.RAG_SEARCH_PURPOSE))
                .andExpect(jsonPath("$.records[0].sourceIp").value("10.20.3.24"))
                .andExpect(jsonPath("$.records[0].result").value("SUCCESS"))
                .andExpect(jsonPath("$.records[6].category").value("SETTINGS"))
                .andExpect(jsonPath("$.records", hasSize(7)));
    }

    @ParameterizedTest(name = "{0}={1}")
    @CsvSource(delimiter = '|', textBlock = """
            category  | WORKSPACE  | 创建工作区
            workspace | cs-chatbot | 修改成员角色
            result    | FAILURE    | 登录失败;API Key 请求被拒绝
            q         | 评测员      | 创建自定义角色
            """)
    void ac2OneConditionLeavesOnlyTheRecordsMatchingIt(String parameter, String value, String expected)
            throws Exception {
        records(zhangWei, get(RECORDS).param(parameter, value))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records[*].action.zh").value(contains(expected.split(";"))));
    }

    @Test
    void ac2TheKeywordAlsoFindsTheActorsAccountTheTargetTheEnglishActionAndTheDetail() throws Exception {
        for (String[] keywordAndAction : new String[][] {{"ZHOU.TING", CHEN_JING_ROLE_CHANGED},
                {"rag-search", RAG_SEARCH_REQUESTED}, {"sign-in FAILED", WU_QIANG_SIGN_IN_FAILED},
                {"已删除的 Key", CI_KEY_REJECTED}, {"吴强", WU_QIANG_SIGN_IN_FAILED}}) {
            records(zhangWei, get(RECORDS).param("q", keywordAndAction[0]))
                    .andExpect(jsonPath("$.records[*].action.zh").value(contains(keywordAndAction[1])));
        }
        records(zhangWei, get(RECORDS).param("q", "1_0 天"))
                .andExpect(jsonPath("$.records", hasSize(0)));
    }

    @ParameterizedTest(name = "range={0}")
    @CsvSource(delimiter = '|', textBlock = """
            today | 申请服务账号
            7d    | 申请服务账号;修改成员角色;登录失败;API Key 请求被拒绝
            30d   | 申请服务账号;修改成员角色;登录失败;API Key 请求被拒绝;创建自定义角色;创建工作区;修改平台设置
            """)
    void ac4ATimeRangeKeepsTheRecordsSinceTheStartOfItsFirstDay(String range, String expected) throws Exception {
        records(zhangWei, get(RECORDS).param("range", range))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records[*].action.zh").value(contains(expected.split(";"))));
    }

    @Test
    void ac4TheLastSevenDaysStartAtMidnightSixDaysAgoInTheBrowsersTimeZone() throws Exception {
        scenario.forgetRecords();
        record("2026-11-25T23:59:59", "zhang.wei", "张伟", AuditAction.WORKSPACE_ARCHIVED, "risk-llm-eval", null,
                null, "10.20.1.8", AuditResult.SUCCESS);
        record("2026-11-26T00:00:00", "zhang.wei", "张伟", AuditAction.WORKSPACE_RESTORED, "risk-llm-eval", null,
                null, "10.20.1.8", AuditResult.SUCCESS);

        records(zhangWei, get(RECORDS).param("range", "7d").param("zone", "Asia/Shanghai"))
                .andExpect(jsonPath("$.records[*].action.zh").value(contains("恢复工作区")));
        // At 2026-12-02 10:00 in Beijing it is still 2026-12-01 in New York: its week starts on 2026-11-25 there,
        // so both are inside it.
        records(zhangWei, get(RECORDS).param("range", "7d").param("zone", "America/New_York"))
                .andExpect(jsonPath("$.records[*].action.zh").value(contains("恢复工作区", "归档工作区")));
    }

    @Test
    void ac4AnUnknownRangeOrTimeZoneIsRefusedWith400() throws Exception {
        records(zhangWei, get(RECORDS).param("range", "90d")).andExpect(status().isBadRequest());
        records(zhangWei, get(RECORDS).param("range", "7d").param("zone", "Mars/Olympus"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ac3SignInAndFailureTogetherLeaveTwoRecords() throws Exception {
        records(zhangWei, get(RECORDS).param("category", "AUTH").param("result", "FAILURE").param("range", "30d"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records[*].action.zh")
                        .value(contains(WU_QIANG_SIGN_IN_FAILED, CI_KEY_REJECTED)));
    }

    @Test
    void ac5ChenJingsRoleChangeCarriesEveryFieldOfItsDetail() throws Exception {
        records(zhangWei, get(RECORDS).param("workspace", CS))
                .andExpect(jsonPath("$.records", hasSize(1)))
                .andExpect(jsonPath("$.records[0].recordCode").value(matchesPattern("AUD-\\d+")))
                .andExpect(jsonPath("$.records[0].occurredAt").value("2026-12-01T09:20:41Z"))
                .andExpect(jsonPath("$.records[0].actor").value("周婷"))
                .andExpect(jsonPath("$.records[0].actorAccount").value("zhou.ting"))
                .andExpect(jsonPath("$.records[0].category").value("MEMBER"))
                .andExpect(jsonPath("$.records[0].action.zh").value(CHEN_JING_ROLE_CHANGED))
                .andExpect(jsonPath("$.records[0].action.en").value("Changed member role"))
                .andExpect(jsonPath("$.records[0].target").value("陈静（chen.jing）"))
                .andExpect(jsonPath("$.records[0].workspaceName").value(CS))
                .andExpect(jsonPath("$.records[0].detail").value("只读 → 标注"))
                .andExpect(jsonPath("$.records[0].sourceIp").value("10.20.5.12"))
                .andExpect(jsonPath("$.records[0].result").value("SUCCESS"));
    }

    @Test
    void ac6AKeywordNothingMatchesLeavesAnEmptyList() throws Exception {
        records(zhangWei, get(RECORDS).param("q", "不存在的关键字"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records", hasSize(0)))
                .andExpect(jsonPath("$.retentionDays").value(180));
    }

    @Test
    void ac7LiNaAskingDirectlyIsRefusedWith403AndSeesNoRecord() throws Exception {
        List<Map<String, Object>> before = auditTable();

        records(liNa, get(RECORDS))
                .andExpect(status().isForbidden())
                .andExpect(content().string(not(containsString("AUD-"))))
                .andExpect(content().string(not(containsString("10.20."))));

        assertThat(auditTable()).isEqualTo(before);
    }

    @Test
    void ac7WithoutALiveSessionTheLogAnswers401AndNothingChanges() throws Exception {
        List<Map<String, Object>> before = auditTable();

        mockMvc.perform(get(RECORDS)).andExpect(status().isUnauthorized())
                .andExpect(content().string(not(containsString("AUD-"))));
        records("not-a-session", get(RECORDS)).andExpect(status().isUnauthorized());

        assertThat(auditTable()).isEqualTo(before);
    }

    List<Map<String, Object>> auditTable() {
        return jdbc.queryForList("SELECT * FROM audit_record ORDER BY seq");
    }

    void record(String beijingTime, String account, String name, AuditAction action, String target,
            String workspace, String detail, String ip, AuditResult result) {
        audit.append(new AuditEntry(at(beijingTime), account, name, action, target, workspace, detail, ip, result));
    }

    ResultActions records(String session, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.cookie(new Cookie("sessionToken", session)));
    }

    static Instant at(String beijingTime) {
        return OffsetDateTime.of(java.time.LocalDateTime.parse(beijingTime), BEIJING.getRules()
                .getOffset(java.time.LocalDateTime.parse(beijingTime))).toInstant();
    }

    /** The service's clock stopped at 2026-12-02 10:00 Beijing time, so "today" and "the last 7 days" have exact edges. */
    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, BEIJING);
        }
    }
}
