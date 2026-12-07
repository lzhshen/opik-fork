package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RISK;
import static com.opik.enterprise.workspace.north.remote.WorkspacesTest.WORKSPACES;
import static com.opik.enterprise.workspace.north.remote.WorkspacesTest.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.pl.WorkspaceArchived;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * US-WS-04 through {@code POST /enterprise-api/workspaces/{workspaceName}/archive} ({@code archiveWorkspace}) and
 * {@code .../restore} ({@code restoreWorkspace}), and what archiving does to everything else: the member's workspace
 * list, Opik's session and key callbacks, the admin console's lists. Real MySQL with fixtures.md data; today is
 * 2026-12-02.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import({MySqlTestcontainer.class, ArchiveWorkspaceTest.Today.class})
@RecordApplicationEvents
class ArchiveWorkspaceTest {

    static final Instant TODAY = Instant.parse("2026-12-02T10:00:00Z");

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    ApplicationEvents events;

    AccessFixtures fixtures;

    String zhangWei;
    String zhouTing;
    String liNa;

    @BeforeEach
    void seed() {
        // One Spring context shares the schema: start every case from fixtures.md as written.
        jdbc.update("DELETE FROM service_account_api_key");
        jdbc.update("DELETE FROM service_account");
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
        zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        zhouTing = fixtures.signIn("zhou.ting", "周婷", "客服技术部");
        liNa = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
    }

    @Test
    void aPlatformAdminArchivesAWorkspace() throws Exception {
        archive(zhangWei, CS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(CS))
                .andExpect(jsonPath("$.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.archivedAt").value("2026-12-02T10:00:00Z"));

        assertThat(stored(CS)).containsEntry("status", "ARCHIVED");
        assertThat(events.stream(WorkspaceArchived.class)).singleElement().satisfies(archived -> {
            assertThat(archived.workspaceName()).isEqualTo(CS);
            assertThat(archived.workspaceId()).isEqualTo(fixtures.workspaceId(CS));
            assertThat(archived.operatorAccount()).isEqualTo("zhang.wei");
            assertThat(archived.occurredAt()).isEqualTo(TODAY);
        });
    }

    @ParameterizedTest(name = "DoD: archiving as {0} is refused with {1} and nothing changes")
    @CsvSource({"nobody, 401", "a made-up session, 401", "zhou.ting, 403", "li.na, 403"})
    void dodOnlyAPlatformAdminMayArchive(String who, int expected) throws Exception {
        List<Map<String, Object>> before = workspaceTable();

        archive(sessionOf(who), CS).andExpect(status().is(expected));

        assertThat(workspaceTable()).isEqualTo(before);
        assertThat(events.stream(WorkspaceArchived.class)).isEmpty();
    }

    @Test
    void ac6TheLastWorkspaceInUseCannotBeArchived() throws Exception {
        archive(zhangWei, CS).andExpect(status().isOk());
        archive(zhangWei, RISK).andExpect(status().isOk());
        List<Map<String, Object>> before = workspaceTable();

        archive(zhangWei, RD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LAST_ACTIVE_WORKSPACE"));

        assertThat(stored(RD)).containsEntry("status", "ACTIVE");
        assertThat(workspaceTable()).isEqualTo(before);
        assertThat(events.stream(WorkspaceArchived.class)).hasSize(2);
    }

    @Test
    void anArchivedWorkspaceCannotBeArchivedAgainAndAnUnknownOneIsNotFound() throws Exception {
        archive(zhangWei, CS).andExpect(status().isOk());
        List<Map<String, Object>> before = workspaceTable();

        archive(zhangWei, CS)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WORKSPACE_ARCHIVED"));
        archive(zhangWei, "no-such-workspace")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("WORKSPACE_NOT_FOUND"));

        assertThat(workspaceTable()).isEqualTo(before);
    }

    String sessionOf(String who) {
        return switch (who) {
            case "nobody" -> null;
            case "a made-up session" -> "not-a-session";
            case "zhou.ting" -> zhouTing;
            case "li.na" -> liNa;
            default -> zhangWei;
        };
    }

    ResultActions archive(String session, String workspace) throws Exception {
        var request = post(WORKSPACES + "/{name}/archive", workspace);
        return mockMvc.perform(session == null ? request : as(session, request));
    }

    ResultActions restore(String session, String workspace) throws Exception {
        var request = post(WORKSPACES + "/{name}/restore", workspace);
        return mockMvc.perform(session == null ? request : as(session, request));
    }

    Map<String, Object> stored(String workspace) {
        return jdbc.queryForMap("SELECT status, archived_at FROM workspace WHERE name = ?", workspace);
    }

    List<Map<String, Object>> workspaceTable() {
        return jdbc.queryForList("SELECT w.name, w.status, w.archived_at, m.account, m.role_id FROM workspace w"
                + " LEFT JOIN workspace_member m ON m.workspace_id = w.id ORDER BY w.name, m.account");
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Today {

        @Bean
        @Primary
        Clock today() {
            return Clock.fixed(TODAY, ZoneOffset.UTC);
        }
    }
}
