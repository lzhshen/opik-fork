package com.opik.enterprise.audit.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.pl.AuditCategory;
import com.opik.enterprise.audit.pl.AuditResult;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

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

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    AuditAppService audit;

    AuditScenario scenario;
    String wangLei;

    @BeforeEach
    void seed() {
        scenario = new AuditScenario(mockMvc, jdbc, identity, audit);
        scenario.reset();
        wangLei = scenario.signIn("wang.lei", "王磊", "研发 · Agent 组");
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
}
