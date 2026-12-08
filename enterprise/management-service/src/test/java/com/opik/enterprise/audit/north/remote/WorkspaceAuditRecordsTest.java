package com.opik.enterprise.audit.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.north.local.AuditEntry;
import com.opik.enterprise.audit.pl.AuditAction;
import com.opik.enterprise.audit.pl.AuditResult;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-AUD-04 through {@code GET /enterprise-api/workspaces/{workspaceName}/audit-records}: a workspace's own records,
 * for its managers and platform admins, never with the source IP.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class WorkspaceAuditRecordsTest {

    static final String RECORDS = "/enterprise-api/workspaces/{workspaceName}/audit-records";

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
    String wangLei;

    @BeforeEach
    void seed() {
        scenario = new AuditScenario(mockMvc, jdbc, identity, audit);
        scenario.reset();
        zhangWei = scenario.signIn("zhang.wei", "张伟", "AI 平台部");
        liNa = scenario.signIn("li.na", "李娜", "研发 · Agent 组");
        wangLei = scenario.signIn("wang.lei", "王磊", "研发 · Agent 组");
        scenario.forgetRecords();
        // fixtures.md's audit samples, oldest first.
        record("2026-11-18T10:30:00Z", "zhang.wei", "张伟", AuditAction.PLATFORM_SETTINGS_CHANGED, "审计日志保留期",
                null, "180 天", "10.20.1.8");
        record("2026-12-01T03:05:27Z", null, "ci-regression-eval", AuditAction.API_KEY_REJECTED, null, RD,
                "原因：使用了已删除的 Key", "10.30.8.15");
        record("2026-12-01T09:20:41Z", "zhou.ting", "周婷", AuditAction.MEMBER_ROLE_CHANGED, "陈静（chen.jing）", CS,
                "只读 → 标注", "10.20.5.12");
        record("2026-12-02T01:40:02Z", "li.na", "李娜", AuditAction.SERVICE_ACCOUNT_REQUESTED, "rag-search-prompts",
                RD, "角色：只读；用途：" + AuditScenario.RAG_SEARCH_PURPOSE, "10.20.3.24");
    }

    @Test
    void ac1LiNaSeesOnlyRdAgentPlatformsRecordsNewestFirstWithoutTheSourceIp() throws Exception {
        records(liNa, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records[*].action.zh").value(contains("申请服务账号", "API Key 请求被拒绝")))
                .andExpect(jsonPath("$.records[*].workspaceName").value(everyItem(is(RD))))
                .andExpect(jsonPath("$.records[0].recordCode").exists())
                .andExpect(jsonPath("$.records[0].actor").value("李娜"))
                .andExpect(jsonPath("$.records[0].target").value("rag-search-prompts"))
                .andExpect(jsonPath("$.records[0].detail").value("角色：只读；用途：" + AuditScenario.RAG_SEARCH_PURPOSE))
                .andExpect(jsonPath("$.records[0].result").value("SUCCESS"))
                .andExpect(jsonPath("$.records[0].sourceIp").doesNotExist())
                .andExpect(jsonPath("$.records[1].sourceIp").doesNotExist());
    }

    @Test
    void ac2TheReasonZhangWeiGaveForRejectingRagSearchPromptsIsInTheRecord() throws Exception {
        String ragSearch = scenario.serviceAccount(liNa, RD, "rag-search-prompts", "read",
                AuditScenario.RAG_SEARCH_PURPOSE);
        scenario.reject(zhangWei, ragSearch, "请说明是线上还是调试用");

        records(liNa, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records[0].action.code").value("SERVICE_ACCOUNT_REJECTED"))
                .andExpect(jsonPath("$.records[0].action.zh").value("驳回服务账号申请"))
                .andExpect(jsonPath("$.records[0].actor").value("张伟"))
                .andExpect(jsonPath("$.records[0].target").value("rag-search-prompts"))
                .andExpect(jsonPath("$.records[0].workspaceName").value(RD))
                .andExpect(jsonPath("$.records[0].detail").value("请说明是线上还是调试用"))
                .andExpect(jsonPath("$.records[0].sourceIp").doesNotExist());
    }

    @Test
    void ac3ZhangWeisCustomRoleAndRetentionChangeAreNotInTheWorkspacesLog() throws Exception {
        scenario.createCustomRole(zhangWei, "评测员", "annotate");
        assertThat(scenario.records()).extracting(record -> record.action().zh()).contains("创建自定义角色",
                "修改平台设置");

        records(liNa, RD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records[*].action.zh").value(contains("申请服务账号", "API Key 请求被拒绝")))
                .andExpect(content().string(not(containsString("评测员"))))
                .andExpect(content().string(not(containsString("审计日志保留期"))));
    }

    @Test
    void ac4TheOverviewAsksForTheFiveNewestRecords() throws Exception {
        for (int day = 3; day <= 7; day++) {
            record("2026-12-0" + day + "T01:00:00Z", "li.na", "李娜", AuditAction.MEMBER_ROLE_CHANGED,
                    "成员" + day, RD, null, "10.20.3.24");
        }

        records(liNa, get(RECORDS, RD).param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records[*].target").value(contains("成员7", "成员6", "成员5", "成员4", "成员3")));
        records(liNa, RD).andExpect(jsonPath("$.records", hasSize(7)));
    }

    @ParameterizedTest(name = "limit={0}")
    @ValueSource(strings = {"0", "-1", "five"})
    void ac4ALimitThatIsNotAPositiveNumberIsRefusedWith400(String limit) throws Exception {
        records(liNa, get(RECORDS, RD).param("limit", limit))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(not(containsString("AUD-"))));
    }

    @Test
    void ac5ZhangWeiStillSeesTheRecentActivityOfAnArchivedWorkspaceWhileItsManagerNoLongerDoes() throws Exception {
        scenario.fixtures.setStatus(RD, "ARCHIVED");

        records(zhangWei, get(RECORDS, RD).param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records[*].action.zh").value(contains("申请服务账号", "API Key 请求被拒绝")))
                .andExpect(jsonPath("$.records[0].sourceIp").doesNotExist());
        records(liNa, RD).andExpect(status().isForbidden());
    }

    @Test
    void ac6WangLeiWhoOnlyWritesInRdAgentPlatformIsRefusedWith403AndSeesNoRecord() throws Exception {
        List<Map<String, Object>> before = auditTable();

        records(wangLei, RD)
                .andExpect(status().isForbidden())
                .andExpect(content().string(not(containsString("AUD-"))))
                .andExpect(content().string(not(containsString("rag-search-prompts"))));

        assertThat(auditTable()).isEqualTo(before);
    }

    @Test
    void ac6LiNaWhoOnlyWritesInCsChatbotIsRefusedWith403AndSeesNoRecord() throws Exception {
        List<Map<String, Object>> before = auditTable();

        records(liNa, CS)
                .andExpect(status().isForbidden())
                .andExpect(content().string(not(containsString("AUD-"))))
                .andExpect(content().string(not(containsString("陈静"))));

        assertThat(auditTable()).isEqualTo(before);
    }

    @Test
    void ac6WithoutALiveSessionTheLogAnswers401AndNothingChanges() throws Exception {
        List<Map<String, Object>> before = auditTable();

        mockMvc.perform(get(RECORDS, RD)).andExpect(status().isUnauthorized())
                .andExpect(content().string(not(containsString("AUD-"))));
        records("not-a-session", RD).andExpect(status().isUnauthorized())
                .andExpect(content().string(not(containsString("AUD-"))));

        assertThat(auditTable()).isEqualTo(before);
    }

    @Test
    void ac6ThePlatformAdminAndTheWorkspacesManagersAreLetIn() throws Exception {
        records(zhangWei, RD).andExpect(status().isOk())
                .andExpect(jsonPath("$.records[*].action.zh").value(contains("申请服务账号", "API Key 请求被拒绝")));
        String zhouTing = scenario.signIn("zhou.ting", "周婷", "客服 · 智能组");
        records(zhouTing, CS).andExpect(status().isOk())
                .andExpect(jsonPath("$.records[*].action.zh").value(contains("修改成员角色")))
                .andExpect(jsonPath("$.records[0].sourceIp").doesNotExist());
    }

    List<Map<String, Object>> auditTable() {
        return jdbc.queryForList("SELECT * FROM audit_record ORDER BY seq");
    }

    void record(String instant, String account, String name, AuditAction action, String target, String workspace,
            String detail, String ip) {
        audit.append(new AuditEntry(java.time.Instant.parse(instant), account, name, action, target, workspace,
                detail, ip, action == AuditAction.API_KEY_REJECTED ? AuditResult.FAILURE : AuditResult.SUCCESS));
    }

    ResultActions records(String session, String workspace) throws Exception {
        return records(session, get(RECORDS, workspace));
    }

    ResultActions records(String session, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.cookie(new Cookie("sessionToken", session)));
    }
}
