package com.opik.enterprise.audit.north.remote;

import static org.assertj.core.api.Assertions.assertThat;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.audit.north.local.AuditAppService;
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
 * US-AUD-01 AC-3 through {@code GET /enterprise-api/auth/callback}: the stub identity source refuses wu.qiang
 * (fixtures.md), and the refusal is recorded as a failed sign-in. Real MySQL.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class SignInFailureAuditTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    AuditAppService audit;

    AuditScenario scenario;

    @BeforeEach
    void seed() {
        scenario = new AuditScenario(mockMvc, jdbc, identity, audit);
        scenario.reset();
    }

    @Test
    void ac3TheIdentitySourceRefusingWuQiangLeavesAFailedSignInRecord() throws Exception {
        scenario.signInThroughIdentitySource("wu.qiang");

        assertThat(scenario.records()).singleElement().satisfies(record -> {
            assertThat(record.category().zh()).isEqualTo("登录认证");
            assertThat(record.action().zh()).isEqualTo("登录失败");
            assertThat(record.detail()).isEqualTo("原因：身份源拒绝");
            assertThat(record.result()).isEqualTo(AuditResult.FAILURE);
            assertThat(record.result().zh()).isEqualTo("失败");
            assertThat(record.actor()).isEqualTo("吴强");
            assertThat(record.actorAccount()).isEqualTo("wu.qiang");
            assertThat(record.target()).isNull();
            assertThat(record.workspaceName()).isNull();
        });
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM identity_user WHERE account = 'wu.qiang'",
                Integer.class)).isZero();
    }
}
