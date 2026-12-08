package com.opik.enterprise.audit.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.pl.AuditRecordView;
import com.opik.enterprise.audit.pl.AuditResult;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * US-AUD-01 AC-4 through Opik's API-key callback {@code POST /opik/auth}: a refused key is answered at once and its
 * record written afterwards (ADR-0004), naming the service account whose key it was, or "未知" for a key nobody ever
 * held; the key itself is never written. Keys are issued and deleted through the real endpoints. Real MySQL.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class ApiKeyRejectionAuditTest {

    private static final String OPIK_BACKEND = "172.18.0.7";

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
    String ciRegressionId;
    String ciRegressionKeyId;
    String ciRegressionKey;

    @BeforeEach
    void seed() throws Exception {
        scenario = new AuditScenario(mockMvc, jdbc, identity, audit);
        scenario.reset();
        jdbc.update("DELETE FROM revoked_api_key");
        zhangWei = scenario.signIn("zhang.wei", "张伟", "AI 平台部");
        liNa = scenario.signIn("li.na", "李娜", "研发 · Agent 组");
        var created = scenario.applyServiceAccount(zhangWei, RD, "ci-regression-eval", "write",
                "CI 流水线跑回归评测，写入实验结果");
        ciRegressionId = scenario.field(created, "id");
        ciRegressionKeyId = scenario.field(created, "initialKey", "id");
        ciRegressionKey = scenario.field(created, "initialKey", "secret");
        scenario.forgetRecords();
    }

    @Test
    void ac4ADeletedKeyOfCiRegressionEvalIsRefusedAndRecordedUnderItsName() throws Exception {
        scenario.revokeKey(liNa, RD, ciRegressionId, ciRegressionKeyId);
        scenario.forgetRecords();

        int status = scenario.opikKeyCallback(ciRegressionKey, RD, OPIK_BACKEND, "experiment_create")
                .getResponse().getStatus();

        assertThat(status).isEqualTo(401);
        assertThat(scenario.awaitRecords(1)).singleElement().satisfies(record -> {
            assertThat(record.actor()).isEqualTo("ci-regression-eval");
            assertThat(record.category().zh()).isEqualTo("登录认证");
            assertThat(record.action().zh()).isEqualTo("API Key 请求被拒绝");
            assertThat(record.workspaceName()).isEqualTo(RD);
            assertThat(record.detail()).isEqualTo("原因：使用了已删除的 Key");
            assertThat(record.result()).isEqualTo(AuditResult.FAILURE);
            assertThat(record.sourceIp()).isEqualTo(OPIK_BACKEND);
            assertThat(record.recordCode()).matches("^AUD-\\d+$");
            assertNoSecret(record);
        });
    }

    @Test
    void ac4TheKeysOfADeletedServiceAccountAreRefusedAsDeletedKeys() throws Exception {
        scenario.deleteServiceAccount(liNa, RD, ciRegressionId);
        scenario.forgetRecords();

        assertThat(scenario.opikKeyCallback(ciRegressionKey, RD, OPIK_BACKEND, "experiment_create")
                .getResponse().getStatus()).isEqualTo(401);

        assertThat(scenario.awaitRecords(1)).singleElement().satisfies(record -> {
            assertThat(record.actor()).isEqualTo("ci-regression-eval");
            assertThat(record.detail()).isEqualTo("原因：使用了已删除的 Key");
        });
    }

    @Test
    void ac4AKeyNobodyEverHeldIsRefusedAndRecordedAsUnknown() throws Exception {
        String madeUp = "opik_sa_00000000000000000000000000000000";

        assertThat(scenario.opikKeyCallback(madeUp, RD, OPIK_BACKEND, "experiment_create")
                .getResponse().getStatus()).isEqualTo(401);

        assertThat(scenario.awaitRecords(1)).singleElement().satisfies(record -> {
            assertThat(record.actor()).isEqualTo("未知");
            assertThat(record.actorAccount()).isNull();
            assertThat(record.action().zh()).isEqualTo("API Key 请求被拒绝");
            assertThat(record.workspaceName()).isEqualTo(RD);
            assertThat(record.detail()).isEqualTo("原因：无效的 Key");
            assertThat(record.result()).isEqualTo(AuditResult.FAILURE);
            assertThat(record.toString()).doesNotContain(madeUp);
        });
    }

    @Test
    void ac4AGoodKeyRefusedHereIsRecordedWithWhyUnderTheServiceAccountsName() throws Exception {
        String ragSearch = scenario.serviceAccount(zhangWei, RD, "rag-search-prompts", "read",
                AuditScenario.RAG_SEARCH_PURPOSE);
        String ragSearchKey = scenario.field(scenario.issueKey(liNa, RD, ragSearch), "secret");
        scenario.forgetRecords();

        assertThat(scenario.opikKeyCallback(ciRegressionKey, CS, OPIK_BACKEND, "experiment_create")
                .getResponse().getStatus()).isEqualTo(403);
        assertThat(scenario.awaitRecords(1)).first().satisfies(record -> {
            assertThat(record.actor()).isEqualTo("ci-regression-eval");
            assertThat(record.workspaceName()).isEqualTo(CS);
            assertThat(record.detail()).isEqualTo("原因：无权访问该工作区");
        });

        assertThat(scenario.opikKeyCallback(ragSearchKey, RD, OPIK_BACKEND, "experiment_create")
                .getResponse().getStatus()).isEqualTo(403);
        assertThat(scenario.awaitRecords(2)).first().satisfies(record -> {
            assertThat(record.actor()).isEqualTo("rag-search-prompts");
            assertThat(record.detail()).isEqualTo("原因：缺少权限");
        });

        scenario.archive(zhangWei, RD);
        scenario.forgetRecords();
        assertThat(scenario.opikKeyCallback(ciRegressionKey, RD, OPIK_BACKEND, "experiment_create")
                .getResponse().getStatus()).isEqualTo(403);
        assertThat(scenario.awaitRecords(1)).singleElement().satisfies(record -> {
            assertThat(record.actor()).isEqualTo("ci-regression-eval");
            assertThat(record.workspaceName()).isEqualTo(RD);
            assertThat(record.detail()).isEqualTo("原因：工作区已归档");
            assertThat(record.result()).isEqualTo(AuditResult.FAILURE);
        });
    }

    @Test
    void ac4AnAllowedKeyLeavesNoRecord() throws Exception {
        assertThat(scenario.opikKeyCallback(ciRegressionKey, RD, OPIK_BACKEND, "experiment_create")
                .getResponse().getStatus()).isEqualTo(200);
        assertThat(scenario.opikKeyCallback(null, RD, OPIK_BACKEND, "experiment_create")
                .getResponse().getStatus()).isEqualTo(401);

        List<AuditRecordView> records = scenario.awaitRecords(1);
        assertThat(records).singleElement()
                .satisfies(record -> assertThat(record.detail()).isEqualTo("原因：无效的 Key"));
    }

    @Test
    void ac4WhenTheRecordCannotBeWrittenOpikIsStillAnsweredAsUsual() throws Exception {
        scenario.revokeKey(liNa, RD, ciRegressionId, ciRegressionKeyId);
        jdbc.execute("RENAME TABLE audit_record TO audit_record_unavailable");
        int status;
        try {
            status = scenario.opikKeyCallback(ciRegressionKey, RD, OPIK_BACKEND, "experiment_create")
                    .getResponse().getStatus();
            Thread.sleep(300);
        } finally {
            jdbc.execute("RENAME TABLE audit_record_unavailable TO audit_record");
        }

        assertThat(status).isEqualTo(401);
    }

    private void assertNoSecret(AuditRecordView record) {
        assertThat(record.toString()).doesNotContain(ciRegressionKey).doesNotContain(ciRegressionKey.substring(8));
    }
}
