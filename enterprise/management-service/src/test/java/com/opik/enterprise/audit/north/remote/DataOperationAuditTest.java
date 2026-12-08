package com.opik.enterprise.audit.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.pl.AuditCategory;
import com.opik.enterprise.audit.pl.AuditResult;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import jakarta.servlet.http.Cookie;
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
 * US-AUD-05 (Seam 1) through Opik's callbacks {@code POST /opik/auth-session} and {@code POST /opik/auth}: a request
 * needing a delete permission is answered at once and recorded afterwards as a data operation (ADR-0004), under the
 * person's or the service account's name, with the path as detail; viewing leaves no record (Q4). Real MySQL.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class DataOperationAuditTest {

    private static final String OPIK_BACKEND = "172.18.0.7";
    private static final String DELETE_TRACES = "/v1/private/traces/delete";
    private static final String RECORDS = "/enterprise-api/audit-records";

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
    String wangLei;
    String liNa;
    String liuYang;
    String ciRegressionKey;

    @BeforeEach
    void seed() throws Exception {
        scenario = new AuditScenario(mockMvc, jdbc, identity, audit);
        scenario.reset();
        zhangWei = scenario.signIn("zhang.wei", "张伟", "AI 平台部");
        wangLei = scenario.signIn("wang.lei", "王磊", "研发 · Agent 组");
        liNa = scenario.signIn("li.na", "李娜", "研发 · Agent 组");
        liuYang = scenario.signIn("liu.yang", "刘洋", "研发 · Agent 组");
        ciRegressionKey = scenario.field(scenario.applyServiceAccount(zhangWei, RD, "ci-regression-eval", "write",
                "CI 流水线跑回归评测，写入实验结果"), "initialKey", "secret");
        scenario.forgetRecords();
    }

    @Test
    void ac1WangLeiDeletingTracesInSupportAgentIsRecordedAsASuccessfulDataOperation() throws Exception {
        int status = scenario.opikSessionCallback(wangLei, RD, DELETE_TRACES, OPIK_BACKEND, "trace_delete")
                .getResponse().getStatus();

        assertThat(status).isEqualTo(200);
        assertThat(scenario.awaitRecords(1)).singleElement().satisfies(record -> {
            assertThat(record.actor()).isEqualTo("王磊");
            assertThat(record.actorAccount()).isEqualTo("wang.lei");
            assertThat(record.category()).isEqualTo(AuditCategory.DATA);
            assertThat(record.category().zh()).isEqualTo("数据操作");
            assertThat(record.action().zh()).isEqualTo("删除 trace");
            assertThat(record.action().en()).isEqualTo("Deleted traces");
            assertThat(record.workspaceName()).isEqualTo(RD);
            assertThat(record.result()).isEqualTo(AuditResult.SUCCESS);
            assertThat(record.detail()).isEqualTo("路径：" + DELETE_TRACES);
            assertThat(record.sourceIp()).isEqualTo(OPIK_BACKEND);
            assertThat(record.toString()).doesNotContain(wangLei);
        });
    }

    @Test
    void ac2LiNaDeletingTheProjectCodeReviewBotIsRecordedAsADataOperation() throws Exception {
        String deleteProject = "/v1/private/projects/0193a1c2-code-review-bot";

        assertThat(scenario.opikSessionCallback(liNa, RD, deleteProject, OPIK_BACKEND, "project_delete")
                .getResponse().getStatus()).isEqualTo(200);

        assertThat(scenario.awaitRecords(1)).singleElement().satisfies(record -> {
            assertThat(record.actor()).isEqualTo("李娜");
            assertThat(record.category().zh()).isEqualTo("数据操作");
            assertThat(record.action().zh()).isEqualTo("删除项目");
            assertThat(record.action().en()).isEqualTo("Deleted project");
            assertThat(record.workspaceName()).isEqualTo(RD);
            assertThat(record.detail()).isEqualTo("路径：" + deleteProject);
            assertThat(record.result()).isEqualTo(AuditResult.SUCCESS);
        });
    }

    @Test
    void ac3ADeletionWithTheKeyOfCiRegressionEvalIsRecordedUnderTheServiceAccount() throws Exception {
        assertThat(scenario.opikKeyCallback(ciRegressionKey, RD, DELETE_TRACES, OPIK_BACKEND,
                new String[] {"trace_delete"}).getResponse().getStatus()).isEqualTo(200);

        assertThat(scenario.awaitRecords(1)).singleElement().satisfies(record -> {
            assertThat(record.actor()).isEqualTo("ci-regression-eval");
            assertThat(record.actorAccount()).isNull();
            assertThat(record.category()).isEqualTo(AuditCategory.DATA);
            assertThat(record.action().zh()).isEqualTo("删除 trace");
            assertThat(record.workspaceName()).isEqualTo(RD);
            assertThat(record.result()).isEqualTo(AuditResult.SUCCESS);
            assertThat(record.sourceIp()).isEqualTo(OPIK_BACKEND);
            assertThat(record.toString()).doesNotContain(ciRegressionKey)
                    .doesNotContain(ciRegressionKey.substring(8)).doesNotContain(ciRegressionKey.substring(0, 12));
        });
    }

    @Test
    void ac4LiuYangDeletingATraceIsRefusedAndRecordedAsAFailure() throws Exception {
        assertThat(scenario.opikSessionCallback(liuYang, RD, DELETE_TRACES, OPIK_BACKEND, "trace_delete")
                .getResponse().getStatus())
                .as("refused: Opik deletes nothing")
                .isEqualTo(403);

        assertThat(scenario.awaitRecords(1)).singleElement().satisfies(record -> {
            assertThat(record.actor()).isEqualTo("刘洋");
            assertThat(record.actorAccount()).isEqualTo("liu.yang");
            assertThat(record.category()).isEqualTo(AuditCategory.DATA);
            assertThat(record.action().zh()).isEqualTo("删除 trace");
            assertThat(record.workspaceName()).isEqualTo(RD);
            assertThat(record.result()).isEqualTo(AuditResult.FAILURE);
        });
    }

    @Test
    void ac4ADeletionWithoutAValidSessionIsRefusedAndNamesNobody() throws Exception {
        assertThat(scenario.opikSessionCallback(null, RD, DELETE_TRACES, OPIK_BACKEND, "trace_delete")
                .getResponse().getStatus()).isEqualTo(401);
        assertThat(scenario.opikSessionCallback("no-such-session", RD, DELETE_TRACES, OPIK_BACKEND,
                "trace_delete").getResponse().getStatus()).isEqualTo(401);
        // a deletion afterwards: once its record is there, the refused ones would have been too
        scenario.opikSessionCallback(wangLei, RD, DELETE_TRACES, OPIK_BACKEND, "trace_delete");

        assertThat(scenario.awaitRecords(1)).singleElement()
                .satisfies(record -> assertThat(record.actor()).isEqualTo("王磊"));
    }

    @Test
    void ac5LiuYangViewingTheLogAndTracesLeavesNoDataOperationRecord() throws Exception {
        assertThat(scenario.opikSessionCallback(liuYang, RD, "/v1/private/projects/support-agent", OPIK_BACKEND,
                "project_data_view").getResponse().getStatus()).isEqualTo(200);
        assertThat(scenario.opikSessionCallback(liuYang, RD, "/v1/private/traces", OPIK_BACKEND)
                .getResponse().getStatus()).isEqualTo(200);
        assertThat(scenario.opikSessionCallback(liuYang, RD, "/v1/private/traces/0193a1c2-trace", OPIK_BACKEND)
                .getResponse().getStatus()).isEqualTo(200);
        // a deletion afterwards: once its record is there, any record of viewing would have been too
        scenario.opikSessionCallback(wangLei, RD, DELETE_TRACES, OPIK_BACKEND, "trace_delete");

        assertThat(scenario.awaitRecords(1)).singleElement()
                .satisfies(record -> assertThat(record.actor()).isEqualTo("王磊"));
    }

    @Test
    void deletingAThreadWhichOpikNamesNoPermissionForIsRecordedAsDeletingTraces() throws Exception {
        String deleteThreads = "/v1/private/traces/threads/delete";

        assertThat(scenario.opikSessionCallback(wangLei, RD, deleteThreads, OPIK_BACKEND)
                .getResponse().getStatus()).isEqualTo(200);

        assertThat(scenario.awaitRecords(1)).singleElement().satisfies(record -> {
            assertThat(record.action().zh()).isEqualTo("删除 trace");
            assertThat(record.detail()).isEqualTo("路径：" + deleteThreads);
        });
    }

    @Test
    void whenTheRecordCannotBeWrittenOpikIsStillAnsweredAsUsual() throws Exception {
        int wangLeiStatus;
        int liuYangStatus;
        int keyStatus;
        jdbc.execute("RENAME TABLE audit_record TO audit_record_unavailable");
        try {
            wangLeiStatus = scenario.opikSessionCallback(wangLei, RD, DELETE_TRACES, OPIK_BACKEND, "trace_delete")
                    .getResponse().getStatus();
            liuYangStatus = scenario.opikSessionCallback(liuYang, RD, DELETE_TRACES, OPIK_BACKEND, "trace_delete")
                    .getResponse().getStatus();
            keyStatus = scenario.opikKeyCallback(ciRegressionKey, RD, DELETE_TRACES, OPIK_BACKEND,
                    new String[] {"trace_delete"}).getResponse().getStatus();
            Thread.sleep(300);
        } finally {
            jdbc.execute("RENAME TABLE audit_record_unavailable TO audit_record");
        }

        assertThat(wangLeiStatus).isEqualTo(200);
        assertThat(liuYangStatus).isEqualTo(403);
        assertThat(keyStatus).isEqualTo(200);
    }

    @Test
    void ac6ZhangWeiSettingTheCategoryToDataOperationsSeesOnlyDataOperations() throws Exception {
        scenario.appendSamples();
        scenario.opikSessionCallback(wangLei, RD, DELETE_TRACES, OPIK_BACKEND, "trace_delete");
        scenario.opikSessionCallback(liNa, RD, "/v1/private/projects/0193a1c2", OPIK_BACKEND, "project_delete");
        scenario.awaitRecords(9);

        records(zhangWei, get(RECORDS).param("category", "DATA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records", hasSize(2)))
                .andExpect(jsonPath("$.records[*].category", everyItem(is("DATA"))))
                .andExpect(jsonPath("$.records[*].action.zh", containsInAnyOrder(
                        "删除 trace", "删除项目")))
                .andExpect(jsonPath("$.records[*].action.en", containsInAnyOrder(
                        "Deleted traces", "Deleted project")))
                .andExpect(jsonPath("$.records[*].detail", hasItem(
                        "路径：" + DELETE_TRACES)));
    }

    @Test
    void ac6LiNaAskingForDataOperationsDirectlyIsRefusedWith403AndNothingChanges() throws Exception {
        scenario.opikSessionCallback(wangLei, RD, DELETE_TRACES, OPIK_BACKEND, "trace_delete");
        scenario.awaitRecords(1);
        List<Map<String, Object>> before = auditTable();

        records(liNa, get(RECORDS).param("category", "DATA"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(not(containsString("AUD-"))))
                .andExpect(content().string(not(containsString(DELETE_TRACES))));

        assertThat(auditTable()).isEqualTo(before);
    }

    @Test
    void ac6WithoutALiveSessionDataOperationsAnswer401AndNothingChanges() throws Exception {
        scenario.opikSessionCallback(wangLei, RD, DELETE_TRACES, OPIK_BACKEND, "trace_delete");
        scenario.awaitRecords(1);
        List<Map<String, Object>> before = auditTable();

        mockMvc.perform(get(RECORDS).param("category", "DATA")).andExpect(status().isUnauthorized())
                .andExpect(content().string(not(containsString("AUD-"))));
        records("not-a-session", get(RECORDS).param("category", "DATA"))
                .andExpect(status().isUnauthorized());

        assertThat(auditTable()).isEqualTo(before);
    }

    private ResultActions records(String session, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.cookie(new Cookie("sessionToken", session)));
    }

    private List<Map<String, Object>> auditTable() {
        return jdbc.queryForList("SELECT * FROM audit_record ORDER BY seq");
    }
}
