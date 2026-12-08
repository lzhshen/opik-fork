package com.opik.enterprise.audit.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import java.sql.SQLSyntaxErrorException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * US-AUD-01 AC-6: an operation that did not happen leaves no success record: refused by a rule (400), by the entry
 * check (401/403), or rolled back because its record could not be written (ADR-0004: record and operation commit
 * together). Real MySQL; the audit table is taken away for a moment to make the write fail.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class FailedOperationsAuditTest {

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
    }

    @Test
    void ac6AnApplicationWithoutANameIsRefusedAndLeavesNoRecord() throws Exception {
        int status = scenario.applyServiceAccount(liNa, RD, "", "read", AuditScenario.RAG_SEARCH_PURPOSE)
                .getResponse().getStatus();

        assertThat(status).isEqualTo(400);
        assertThat(scenario.records()).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM service_account", Integer.class)).isZero();
    }

    @Test
    void ac6WithoutTheRightToDoItNothingHappensAndNothingIsRecorded() throws Exception {
        assertThat(scenario.applyServiceAccount("no-such-session", RD, "rag-search-prompts", "read",
                AuditScenario.RAG_SEARCH_PURPOSE).getResponse().getStatus()).isEqualTo(401);
        assertThat(scenario.applyServiceAccount(wangLei, RD, "rag-search-prompts", "read",
                AuditScenario.RAG_SEARCH_PURPOSE).getResponse().getStatus()).isEqualTo(403);
        assertThat(scenario.createWorkspace(liNa, "rd-search-team", "sun.hao").getResponse().getStatus())
                .isEqualTo(403);
        assertThat(scenario.archive(liNa, RD).getResponse().getStatus()).isEqualTo(403);

        assertThat(scenario.records()).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM service_account", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM workspace WHERE name = 'rd-search-team'",
                Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT status FROM workspace WHERE name = ?", String.class, RD))
                .isEqualTo("ACTIVE");
    }

    @Test
    void ac6WhenItsRecordCannotBeWrittenTheOperationIsRolledBack() throws Exception {
        jdbc.execute("RENAME TABLE audit_record TO audit_record_unavailable");
        try {
            // MockMvc hands back what the servlet container would answer with 500.
            assertThatThrownBy(() -> scenario.createWorkspace(zhangWei, "rd-search-team", "sun.hao"))
                    .hasRootCauseInstanceOf(SQLSyntaxErrorException.class);
        } finally {
            jdbc.execute("RENAME TABLE audit_record_unavailable TO audit_record");
        }

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM workspace WHERE name = 'rd-search-team'",
                Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM workspace_member WHERE account = 'sun.hao'",
                Integer.class)).isEqualTo(1);
        assertThat(scenario.records()).isEmpty();
    }
}
