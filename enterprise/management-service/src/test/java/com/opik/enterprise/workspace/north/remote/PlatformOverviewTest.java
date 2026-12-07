package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RISK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * US-ADM-01: the admin console overview's to-do list and numbers from the workspace context, through {@code GET
 * /enterprise-api/workspaces/summary} and {@code GET /enterprise-api/service-accounts/summary}. Real MySQL,
 * fixtures.md data.
 */
@SpringBootTest(properties = {"enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class PlatformOverviewTest {

    private static final String RD_SEARCH = "rd-search-team";
    private static final List<String> SUMMARIES = List.of("/enterprise-api/workspaces/summary",
            "/enterprise-api/service-accounts/summary");

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    AccessFixtures fixtures;

    String zhangWei;
    String liNa;
    String ragSearchId;

    @BeforeEach
    void seed() {
        // One Spring context shares the schema: start every case from fixtures.md as written.
        cleanServiceAccounts();
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
        zhangWei = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        liNa = fixtures.signIn("li.na", "李娜", "研发 · Agent 组");
        serviceAccount(RD, "support-agent-prod", "read", "ACTIVE", "2026-11-10 09:00:00");
        serviceAccount(RD, "ci-regression-eval", "write", "ACTIVE", "2026-11-15 09:00:00");
        serviceAccount(CS, "online-assistant-feedback", "write", "ACTIVE", "2026-11-18 09:00:00");
        ragSearchId = serviceAccount(RD, "rag-search-prompts", "read", "PENDING_APPROVAL", "2026-12-01 09:00:00");
    }

    @AfterEach
    void cleanServiceAccounts() {
        // Other workspace tests share this schema and delete from workspace without knowing about service_account.
        jdbc.update("DELETE FROM service_account_api_key");
        jdbc.update("DELETE FROM service_account");
    }

    @Test
    void ac5TheWorkspacesCardCountsTheThreeWorkspacesAndNothingNeedsAManager() throws Exception {
        workspaceSummary(zhangWei)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeCount").value(3))
                .andExpect(jsonPath("$.archivedCount").value(0))
                .andExpect(jsonPath("$.workspacesWithoutManager").isEmpty());
    }

    @Test
    void ac6AnArchivedWorkspaceIsCountedApartAndNeverNeedsAManager() throws Exception {
        fixtures.setStatus(RISK, "ARCHIVED");
        fixtures.removeMember(RISK, "sun.hao");

        workspaceSummary(zhangWei)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeCount").value(2))
                .andExpect(jsonPath("$.archivedCount").value(1))
                .andExpect(jsonPath("$.workspacesWithoutManager").isEmpty());
    }

    @Test
    void ac3AWorkspaceInUseWithoutAManagerIsListedForAttention() throws Exception {
        fixtures.workspace(RD_SEARCH, "ACTIVE", "2026-12-02 09:00:00");
        fixtures.member(RD_SEARCH, "wang.lei", "write");

        workspaceSummary(zhangWei)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeCount").value(4))
                .andExpect(jsonPath("$.workspacesWithoutManager.length()").value(1))
                .andExpect(jsonPath("$.workspacesWithoutManager[0]").value(RD_SEARCH));
    }

    @Test
    void ac5TheServiceAccountsCardCountsThoseInEffectAndThePendingRequestApart() throws Exception {
        serviceAccountSummary(zhangWei)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeCount").value(3))
                .andExpect(jsonPath("$.pendingApprovalCount").value(1));
    }

    @Test
    void ac4OnceTheRequestIsApprovedNothingWaitsAnyMore() throws Exception {
        mockMvc.perform(post("/enterprise-api/service-accounts/{id}/approve", ragSearchId)
                        .cookie(new Cookie("sessionToken", zhangWei)))
                .andExpect(status().isOk());

        serviceAccountSummary(zhangWei)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeCount").value(4))
                .andExpect(jsonPath("$.pendingApprovalCount").value(0));
    }

    @Test
    void theServiceAccountsOfAnArchivedWorkspaceNoLongerCountAsInEffect() throws Exception {
        fixtures.setStatus(CS, "ARCHIVED");

        serviceAccountSummary(zhangWei)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeCount").value(2))
                .andExpect(jsonPath("$.pendingApprovalCount").value(1));
    }

    @Test
    void aWorkspaceManagerOrMemberAskingDirectlyIsRefusedWith403AndNothingChanges() throws Exception {
        String wangLei = fixtures.signIn("wang.lei", "王磊", "研发 · Agent 组");
        Snapshot before = snapshot();

        for (String refused : List.of(liNa, wangLei)) {
            for (String summary : SUMMARIES) {
                mockMvc.perform(get(summary).cookie(new Cookie("sessionToken", refused)))
                        .andExpect(status().isForbidden())
                        .andExpect(content().string(not(containsString("Count"))));
            }
        }

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void withoutALiveSessionTheSummariesAnswer401AndNothingChanges() throws Exception {
        String signedOut = fixtures.signIn("zhang.wei", "张伟", "AI 平台部");
        identity.signOut(signedOut);
        Snapshot before = snapshot();

        for (String summary : SUMMARIES) {
            mockMvc.perform(get(summary)).andExpect(status().isUnauthorized());
            for (String session : List.of("not-a-session", signedOut)) {
                mockMvc.perform(get(summary).cookie(new Cookie("sessionToken", session)))
                        .andExpect(status().isUnauthorized());
            }
        }

        assertThat(snapshot()).isEqualTo(before);
    }

    private Snapshot snapshot() {
        return new Snapshot(jdbc.queryForList("SELECT id, name, status FROM workspace ORDER BY id"),
                jdbc.queryForList("SELECT workspace_id, account, role_id FROM workspace_member"
                        + " ORDER BY workspace_id, account"),
                jdbc.queryForList("SELECT id, status FROM service_account ORDER BY id"));
    }

    private record Snapshot(List<Map<String, Object>> workspaces, List<Map<String, Object>> members,
            List<Map<String, Object>> serviceAccounts) {
    }

    private String serviceAccount(String workspace, String name, String roleId, String status, String createdAt) {
        String id = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO service_account (id, workspace_id, name, role_id, purpose, status, requested_by,"
                + " created_at) SELECT ?, id, ?, ?, ?, ?, ?, ? FROM workspace WHERE name = ?",
                id, name, roleId, "fixtures.md", status, "li.na", createdAt, workspace);
        return id;
    }

    ResultActions serviceAccountSummary(String sessionToken) throws Exception {
        return mockMvc.perform(get("/enterprise-api/service-accounts/summary")
                .cookie(new Cookie("sessionToken", sessionToken)));
    }

    ResultActions workspaceSummary(String sessionToken) throws Exception {
        return mockMvc.perform(get("/enterprise-api/workspaces/summary")
                .cookie(new Cookie("sessionToken", sessionToken)));
    }
}
