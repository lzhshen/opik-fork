package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RISK;
import static com.opik.enterprise.workspace.north.remote.WorkspacesTest.WORKSPACES;
import static com.opik.enterprise.workspace.north.remote.WorkspacesTest.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opik.enterprise.workspace.pl.WorkspaceArchived;
import com.opik.enterprise.workspace.pl.WorkspaceRestored;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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

    private static final ObjectMapper JSON = new ObjectMapper();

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

    /** online-assistant-feedback in cs-chatbot, Write, in effect, made through the real endpoint; its key. */
    String onlineAssistantFeedbackKey() throws Exception {
        String json = JSON.writeValueAsString(Map.of("name", "online-assistant-feedback", "role", "Write",
                "purpose", "线上客服助手回写用户反馈分数"));
        String created = mockMvc.perform(as(zhangWei, post(WORKSPACES + "/{name}/service-accounts", CS))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JSON.readTree(created).get("initialKey").get("secret").asText();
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

    @Test
    void ac2OnceArchivedItsMembersCannotEnterIt() throws Exception {
        archive(zhangWei, CS).andExpect(status().isOk());

        mockMvc.perform(as(zhouTing, get(WORKSPACES + "/mine")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(as(liNa, get(WORKSPACES + "/mine")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name").value(org.hamcrest.Matchers.contains(RD)));
        sessionCallback(zhouTing, CS, "/v1/private/projects", "project_data_view")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.user").doesNotExist());
        mockMvc.perform(as(zhouTing, get(WORKSPACES + "/{name}/my-permissions", CS)))
                .andExpect(status().isForbidden());
    }

    @Test
    void ac3OnceArchivedItsServiceAccountKeysAreRefusedAndShownAsArchived() throws Exception {
        String key = onlineAssistantFeedbackKey();
        keyCallback(key, CS, "/v1/private/traces/feedback-scores", "trace_span_thread_annotate")
                .andExpect(status().isOk());

        archive(zhangWei, CS).andExpect(status().isOk());

        keyCallback(key, CS, "/v1/private/traces/feedback-scores", "trace_span_thread_annotate")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.user").doesNotExist());
        mockMvc.perform(as(zhangWei, get("/enterprise-api/service-accounts")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("online-assistant-feedback"))
                .andExpect(jsonPath("$[0].workspaceName").value(CS))
                .andExpect(jsonPath("$[0].workspaceArchived").value(true));
        mockMvc.perform(as(zhangWei, get(WORKSPACES + "/{name}", CS)))
                .andExpect(jsonPath("$.serviceAccounts[0].workspaceArchived").value(true));
    }

    @Test
    void ac3AServiceAccountInAWorkspaceInUseIsNotShownAsArchived() throws Exception {
        onlineAssistantFeedbackKey();

        mockMvc.perform(as(zhangWei, get("/enterprise-api/service-accounts")))
                .andExpect(jsonPath("$[0].workspaceArchived").value(false));
    }

    @Test
    void ac4TheArchivedWorkspaceIsListedLastAndItsDetailTellsWhenItWasArchived() throws Exception {
        onlineAssistantFeedbackKey();
        archive(zhangWei, CS).andExpect(status().isOk());

        mockMvc.perform(as(zhangWei, get(WORKSPACES)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name").value(org.hamcrest.Matchers.contains(RD, RISK, CS)))
                .andExpect(jsonPath("$[2].status").value("ARCHIVED"))
                .andExpect(jsonPath("$[2].archivedAt").value("2026-12-02T10:00:00Z"))
                .andExpect(jsonPath("$[0].archivedAt").doesNotExist());
        mockMvc.perform(as(zhangWei, get(WORKSPACES + "/{name}", CS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.archivedAt").value("2026-12-02T10:00:00Z"))
                .andExpect(jsonPath("$.members[*].account").value(
                        org.hamcrest.Matchers.contains("zhou.ting", "li.na", "chen.jing")))
                .andExpect(jsonPath("$.serviceAccounts[*].name").value(
                        org.hamcrest.Matchers.contains("online-assistant-feedback")));
    }

    @Test
    void ac7AnArchivedWorkspacesNameCannotBeUsedAgain() throws Exception {
        archive(zhangWei, CS).andExpect(status().isOk());
        List<Map<String, Object>> before = workspaceTable();

        mockMvc.perform(as(zhangWei, WorkspacesTest.create(CS, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WORKSPACE_NAME_TAKEN"));

        assertThat(workspaceTable()).isEqualTo(before);
    }

    @Test
    void ac5RestoredEverythingIsAsBefore() throws Exception {
        String key = onlineAssistantFeedbackKey();
        archive(zhangWei, CS).andExpect(status().isOk());

        restore(zhangWei, CS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(CS))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.archivedAt").doesNotExist())
                .andExpect(jsonPath("$.members[*].account").value(
                        org.hamcrest.Matchers.contains("zhou.ting", "li.na", "chen.jing")))
                .andExpect(jsonPath("$.serviceAccounts[*].name").value(
                        org.hamcrest.Matchers.contains("online-assistant-feedback")));

        assertThat(stored(CS)).containsEntry("status", "ACTIVE").containsEntry("archived_at", null);
        assertThat(events.stream(WorkspaceRestored.class)).singleElement().satisfies(restored -> {
            assertThat(restored.workspaceName()).isEqualTo(CS);
            assertThat(restored.workspaceId()).isEqualTo(fixtures.workspaceId(CS));
            assertThat(restored.operatorAccount()).isEqualTo("zhang.wei");
            assertThat(restored.occurredAt()).isEqualTo(TODAY);
        });
        mockMvc.perform(as(zhouTing, get(WORKSPACES + "/mine")))
                .andExpect(jsonPath("$[*].name").value(org.hamcrest.Matchers.contains(CS)))
                .andExpect(jsonPath("$[0].role").value("Manage"));
        mockMvc.perform(as(zhouTing, get(WORKSPACES + "/{name}/my-permissions", CS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("Manage"));
        sessionCallback(zhouTing, CS, "/v1/private/projects", "project_data_view")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user").value("zhou.ting"))
                .andExpect(jsonPath("$.workspaceName").value(CS));
        keyCallback(key, CS, "/v1/private/traces/feedback-scores", "trace_span_thread_annotate")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user").value("online-assistant-feedback"));
    }

    @ParameterizedTest(name = "DoD: restoring as {0} is refused with {1} and nothing changes")
    @CsvSource({"nobody, 401", "a made-up session, 401", "zhou.ting, 403", "li.na, 403"})
    void dodOnlyAPlatformAdminMayRestore(String who, int expected) throws Exception {
        archive(zhangWei, CS).andExpect(status().isOk());
        List<Map<String, Object>> before = workspaceTable();

        restore(sessionOf(who), CS).andExpect(status().is(expected));

        assertThat(workspaceTable()).isEqualTo(before);
        assertThat(events.stream(WorkspaceRestored.class)).isEmpty();
    }

    @Test
    void aWorkspaceInUseCannotBeRestored() throws Exception {
        List<Map<String, Object>> before = workspaceTable();

        restore(zhangWei, CS)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WORKSPACE_NOT_ARCHIVED"));
        restore(zhangWei, "no-such-workspace").andExpect(status().isNotFound());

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

    /** Opik's session callback ({@code authorizeSession}) with the {@code sessionToken} cookie it forwards. */
    ResultActions sessionCallback(String session, String workspace, String path, String permission)
            throws Exception {
        return mockMvc.perform(post("/opik/auth-session").cookie(new Cookie("sessionToken", session))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(callbackBody(workspace, path, permission))));
    }

    /** Opik's API-key callback ({@code authorizeApiKey}) with the key as is in {@code Authorization}. */
    ResultActions keyCallback(String key, String workspace, String path, String permission) throws Exception {
        return mockMvc.perform(post("/opik/auth").header(HttpHeaders.AUTHORIZATION, key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(callbackBody(workspace, path, permission))));
    }

    private static Map<String, Object> callbackBody(String workspace, String path, String permission) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("workspaceName", workspace);
        body.put("path", path);
        body.put("requiredPermissions", List.of(permission));
        return body;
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
