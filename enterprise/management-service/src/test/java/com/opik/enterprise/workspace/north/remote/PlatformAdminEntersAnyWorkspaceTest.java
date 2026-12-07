package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AccessFixtures.CS;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RD;
import static com.opik.enterprise.workspace.north.remote.AccessFixtures.RISK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-WS-05 through the management service: 张伟, platform admin and member of no workspace, enters any workspace not
 * archived as its manager without showing up among its members, while 李娜, a member, is refused the admin console's
 * list and another manager's member list (401/403, nothing changed). Real MySQL, fixtures.md data, risk-llm-eval
 * archived as in AC-4.
 */
@SpringBootTest(properties = "enterprise.identity.initial-platform-admins=zhang.wei")
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class PlatformAdminEntersAnyWorkspaceTest {

    private static final String WORKSPACES = "/enterprise-api/workspaces";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    ObjectMapper json;

    AccessFixtures fixtures;

    @BeforeEach
    void seed() {
        // One Spring context shares the schema: start every case from fixtures.md as written.
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
        fixtures.setStatus(RISK, "ARCHIVED");
    }

    @Test
    void ac4ZhangWeiCanEnterEveryWorkspaceNotArchivedAsManage() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei");

        assertThat(namesAndRoles(perform(zhangWei, get(WORKSPACES + "/mine"))))
                .containsExactly(RD + "=Manage", CS + "=Manage");
    }

    @Test
    void ac2InCsChatbotZhangWeiHoldsEveryManagePermission() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei");

        perform(zhangWei, get(WORKSPACES + "/" + CS + "/my-permissions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("Manage"))
                .andExpect(jsonPath("$.permissions.length()").value(41))
                .andExpect(jsonPath("$.permissions[?(@ == 'member_manage')]").exists())
                .andExpect(jsonPath("$.permissions[?(@ == 'workspace_settings_configure')]").exists())
                .andExpect(jsonPath("$.permissions[?(@ == 'dashboard_view')]").exists());
    }

    @Test
    void ac2Ac5ZhangWeiManagesTheMembersOfAWorkspaceWithoutBeingOneOfThem() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei");

        assertThat(accounts(perform(zhangWei, get(WORKSPACES + "/" + CS + "/members"))))
                .containsExactlyInAnyOrder("zhou.ting", "li.na", "chen.jing");
        assertThat(accounts(perform(zhangWei, get(WORKSPACES + "/" + RD + "/members"))))
                .containsExactlyInAnyOrder("li.na", "wang.lei", "liu.yang");
    }

    @Test
    void ac4AnArchivedWorkspaceCannotBeEnteredEvenByAPlatformAdmin() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei");

        perform(zhangWei, get(WORKSPACES + "/" + RISK + "/my-permissions"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.role").doesNotExist());
    }

    @Test
    void ac6LiNaIsRefusedTheAdminConsoleAndCsChatbotsMembersAndNothingChanges() throws Exception {
        String liNa = fixtures.signIn("li.na");
        Map<String, Integer> before = rowCounts();

        perform(liNa, get(WORKSPACES))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$[0]").doesNotExist());
        // Write in cs-chatbot: its members are its manager's to see.
        perform(liNa, get(WORKSPACES + "/" + CS + "/members"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$[0]").doesNotExist());

        assertThat(rowCounts()).isEqualTo(before);
    }

    @Test
    void ac6WithoutALiveSessionEveryWayInIsRefusedWith401AndNothingChanges() throws Exception {
        String signedOut = fixtures.signIn("zhang.wei");
        identity.signOut(signedOut);
        Map<String, Integer> before = rowCounts();

        for (String path : List.of(WORKSPACES, WORKSPACES + "/mine", WORKSPACES + "/" + CS + "/my-permissions",
                WORKSPACES + "/" + CS + "/members")) {
            mockMvc.perform(get(path)).andExpect(status().isUnauthorized()).andExpect(jsonPath("$[0]").doesNotExist());
            perform(signedOut, get(path)).andExpect(status().isUnauthorized());
        }

        assertThat(rowCounts()).isEqualTo(before);
    }

    private ResultActions perform(String sessionToken, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.cookie(new Cookie("sessionToken", sessionToken)));
    }

    private List<String> namesAndRoles(ResultActions result) throws Exception {
        List<String> entries = new ArrayList<>();
        for (JsonNode workspace : body(result)) {
            entries.add(workspace.get("name").asText() + "=" + workspace.path("role").asText());
        }
        return entries;
    }

    private List<String> accounts(ResultActions result) throws Exception {
        List<String> accounts = new ArrayList<>();
        for (JsonNode member : body(result)) {
            accounts.add(member.get("account").asText());
        }
        return accounts;
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private Map<String, Integer> rowCounts() {
        return Map.of(
                "workspace", count("workspace"),
                "workspace_member", count("workspace_member"),
                "identity_session", count("identity_session"));
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }
}
