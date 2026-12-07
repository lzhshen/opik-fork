package com.opik.enterprise.usage.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.north.remote.AccessFixtures;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import java.util.List;
import java.time.ZoneOffset;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * US-ADM-02: the platform's spans per day and per workspace through {@code /enterprise-api/usage/*}, read from the
 * usage table the startup collection filled from the CAP-USAGE stand-in (fixtures.md). Real MySQL.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub", "enterprise.usage.source=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class UsageQueriesTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    AccessFixtures fixtures;
    String zhangWei;

    @BeforeEach
    void seed() {
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
        zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
    }

    @ParameterizedTest(name = "近 {0} 天")
    @ValueSource(ints = {7, 30, 90})
    void ac1TheTrendShowsTheLastDaysAndTheirTotal(int days) throws Exception {
        LocalDate yesterday = LocalDate.now(ZoneOffset.UTC).minusDays(1);

        MvcResult result = dailySpans(zhangWei, days)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.days").value(days))
                .andExpect(jsonPath("$.points.length()").value(days))
                .andExpect(jsonPath("$.points[0].date").value(yesterday.minusDays(days - 1).toString()))
                .andExpect(jsonPath("$.points[" + (days - 1) + "].date").value(yesterday.toString()))
                .andExpect(jsonPath("$.points[" + (days - 1) + "].spans").value(150_976))
                .andReturn();
        String body = result.getResponse().getContentAsString();
        List<Number> spans = JsonPath.read(body, "$.points[*].spans");

        assertThat(((Number) JsonPath.read(body, "$.total")).longValue())
                .isEqualTo(spans.stream().mapToLong(Number::longValue).sum());
    }

    @Test
    void ac1TheLast30DaysAddUpToTheThreeWorkspaces() throws Exception {
        dailySpans(zhangWei, 30)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2_870_112 + 1_102_330 + 18_930));
    }

    ResultActions dailySpans(String sessionToken, int days) throws Exception {
        return mockMvc.perform(get("/enterprise-api/usage/daily-spans").param("days", String.valueOf(days))
                .cookie(new Cookie("sessionToken", sessionToken)));
    }
}
