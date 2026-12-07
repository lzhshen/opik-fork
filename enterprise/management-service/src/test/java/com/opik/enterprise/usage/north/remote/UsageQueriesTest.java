package com.opik.enterprise.usage.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.north.remote.AccessFixtures;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * US-ADM-02: the platform's spans per day and per workspace through {@code /enterprise-api/usage/*}, read from the
 * usage table the startup collection filled from the CAP-USAGE stand-in (fixtures.md). Real MySQL.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub", "enterprise.usage.source=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class UsageQueriesTest {

    private static final List<String> PLATFORM_USAGE = List.of("/enterprise-api/usage/daily-spans?days=30",
            "/enterprise-api/usage/workspaces");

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

    @Test
    void ac4WorkspacesComeHighestFirstWithTheirShare() throws Exception {
        get(zhangWei, "/enterprise-api/usage/workspaces")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.workspaces.length()").value(3))
                .andExpect(jsonPath("$.workspaces[0].workspace").value("cs-chatbot"))
                .andExpect(jsonPath("$.workspaces[0].spans").value(2_870_112))
                .andExpect(jsonPath("$.workspaces[0].sharePercent").value(71.9))
                .andExpect(jsonPath("$.workspaces[1].workspace").value("rd-agent-platform"))
                .andExpect(jsonPath("$.workspaces[1].spans").value(1_102_330))
                .andExpect(jsonPath("$.workspaces[2].workspace").value("risk-llm-eval"))
                .andExpect(jsonPath("$.workspaces[2].spans").value(18_930));
    }

    @Test
    void ac6YesterdaysSpansAndTheChangeOnTheDayBefore() throws Exception {
        dailySpans(zhangWei, 7)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.yesterday.spans").value(150_976))
                .andExpect(jsonPath("$.yesterday.changePercent").value(8));
    }

    @Test
    void ac6TheWorkspaceCardReadsTheSameForThePlatformAdminAndTheWorkspaceMembers() throws Exception {
        String liNa = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
        String wangLei = fixtures.signIn("wang.lei", "王磊", "研发 · Agent 组");

        for (String reader : List.of(zhangWei, liNa, wangLei)) {
            get(reader, "/enterprise-api/usage/workspaces/rd-agent-platform")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.available").value(true))
                    .andExpect(jsonPath("$.workspace").value("rd-agent-platform"))
                    .andExpect(jsonPath("$.spans").value(1_102_330));
        }
    }

    @Test
    void workspaceManagersAndMembersAskingForThePlatformsUsageAreRefusedWith403AndNothingChanges() throws Exception {
        String liNa = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
        String wangLei = fixtures.signIn("wang.lei", "王磊", "研发 · Agent 组");
        Snapshot before = snapshot();

        for (String refused : List.of(liNa, wangLei)) {
            for (String path : PLATFORM_USAGE) {
                get(refused, path)
                        .andExpect(status().isForbidden())
                        .andExpect(content().string(not(containsString("spans"))));
            }
        }

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void someoneOutsideTheWorkspaceIsRefusedItsUsageWith403AndNothingChanges() throws Exception {
        String wangLei = fixtures.signIn("wang.lei", "王磊", "研发 · Agent 组");
        String sunHao = fixtures.signIn("sun.hao", "孙浩", "风控部");
        Snapshot before = snapshot();

        for (String outsider : List.of(wangLei, sunHao)) {
            get(outsider, "/enterprise-api/usage/workspaces/cs-chatbot")
                    .andExpect(status().isForbidden())
                    .andExpect(content().string(not(containsString("spans"))));
        }

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void withoutALiveSessionEveryUsageQueryAnswers401AndNothingChanges() throws Exception {
        String signedOut = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        identity.signOut(signedOut);
        Snapshot before = snapshot();

        for (String path : List.of(PLATFORM_USAGE.get(0), PLATFORM_USAGE.get(1),
                "/enterprise-api/usage/workspaces/rd-agent-platform")) {
            mockMvc.perform(MockMvcRequestBuilders.get(path)).andExpect(status().isUnauthorized());
            for (String session : List.of("not-a-session", signedOut)) {
                get(session, path).andExpect(status().isUnauthorized());
            }
        }

        assertThat(snapshot()).isEqualTo(before);
    }

    private Snapshot snapshot() {
        return new Snapshot(jdbc.queryForList("SELECT id, name, status FROM workspace ORDER BY id"),
                jdbc.queryForList("SELECT workspace_id, account, role_id FROM workspace_member"
                        + " ORDER BY workspace_id, account"),
                jdbc.queryForList("SELECT workspace_name, usage_date, span_count FROM workspace_daily_usage"
                        + " ORDER BY usage_date, workspace_name"));
    }

    private record Snapshot(List<Map<String, Object>> workspaces, List<Map<String, Object>> members,
            List<Map<String, Object>> usage) {
    }

    ResultActions get(String sessionToken, String path) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.get(path).cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions dailySpans(String sessionToken, int days) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.get("/enterprise-api/usage/daily-spans").param("days", String.valueOf(days))
                .cookie(new Cookie("sessionToken", sessionToken)));
    }
}
