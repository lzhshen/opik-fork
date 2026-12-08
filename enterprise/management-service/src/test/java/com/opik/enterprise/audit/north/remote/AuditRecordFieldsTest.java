package com.opik.enterprise.audit.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.audit.north.local.AuditAppService;
import com.opik.enterprise.audit.pl.AuditResult;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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

/**
 * US-AUD-01 AC-5 through {@code POST /enterprise-api/workspaces/rd-agent-platform/members}: the record has every field
 * of rules.md §7, the source address taken from the proxy's {@code X-Forwarded-For} or else the peer. Real MySQL.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class AuditRecordFieldsTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    AuditAppService audit;

    AuditScenario scenario;
    String liNa;

    @BeforeEach
    void seed() {
        scenario = new AuditScenario(mockMvc, jdbc, identity, audit);
        scenario.reset();
        liNa = scenario.signIn("li.na", "李娜", "研发 · Agent 组");
    }

    @Test
    void ac5LiNaAddingGaoPengAsWriteLeavesARecordWithEveryField() throws Exception {
        Instant before = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        scenario.send(liNa, post("/enterprise-api/workspaces/{w}/members", RD)
                        .header("X-Forwarded-For", "10.20.3.24, 172.18.0.5"),
                Map.of("accounts", List.of("gao.peng"), "roleId", "write"));

        assertThat(scenario.records()).singleElement().satisfies(record -> {
            assertThat(record.recordCode()).matches("^AUD-\\d+$");
            assertThat(record.occurredAt()).isBetween(before, Instant.now());
            assertThat(record.actor()).isEqualTo("李娜");
            assertThat(record.actorAccount()).isEqualTo("li.na");
            assertThat(record.category().zh()).isEqualTo("成员与角色");
            assertThat(record.action().zh()).isEqualTo("添加成员");
            assertThat(record.target()).isEqualTo("高鹏（gao.peng）");
            assertThat(record.workspaceName()).isEqualTo(RD);
            assertThat(record.detail()).isEqualTo("角色：读写");
            assertThat(record.sourceIp()).isEqualTo("10.20.3.24");
            assertThat(record.result()).isEqualTo(AuditResult.SUCCESS);
        });
    }

    @Test
    void ac5WithoutAProxyTheSourceIsThePeerAndEveryRecordHasItsOwnNumber() throws Exception {
        scenario.addMembers(liNa, RD, "write", "gao.peng");
        scenario.addMembers(liNa, RD, "read", "xu.li");

        assertThat(scenario.records()).hasSize(2).allSatisfy(record ->
                assertThat(record.sourceIp()).isEqualTo("127.0.0.1"));
        assertThat(scenario.records()).extracting(record -> record.recordCode()).doesNotHaveDuplicates();
    }
}
