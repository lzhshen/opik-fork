package com.opik.enterprise.workspace.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.workspace.pl.WorkspaceCreated;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-WS-01 through {@code /enterprise-api/workspaces}: the admin console's workspace list and creating a workspace.
 * Real MySQL with fixtures.md data; people sign in like a real login.
 */
@SpringBootTest(properties = "enterprise.identity.initial-platform-admins=zhang.wei")
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
@RecordApplicationEvents
class WorkspacesTest {

    static final String WORKSPACES = "/enterprise-api/workspaces";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    ApplicationEvents events;

    AccessFixtures fixtures;

    @BeforeEach
    void seed() {
        // One Spring context shares the schema: start every case from fixtures.md as written.
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
    }

    @Test
    void ac1AnOrdinaryMemberIsRefusedTheListAndCreatingWith403AndNothingChanges() throws Exception {
        String liNa = fixtures.signIn("li.na");
        int workspacesBefore = count("workspace");
        int membersBefore = count("workspace_member");

        mockMvc.perform(as(liNa, get(WORKSPACES))).andExpect(status().isForbidden());
        mockMvc.perform(as(liNa, create("rd-search-team", "li.na")))
                .andExpect(status().isForbidden());

        assertThat(count("workspace")).isEqualTo(workspacesBefore);
        assertThat(count("workspace_member")).isEqualTo(membersBefore);
    }

    @Test
    void ac1WithoutASessionTheListAndCreatingAreRefusedWith401AndNothingChanges() throws Exception {
        int workspacesBefore = count("workspace");

        mockMvc.perform(get(WORKSPACES)).andExpect(status().isUnauthorized());
        mockMvc.perform(as("not-a-session", get(WORKSPACES))).andExpect(status().isUnauthorized());
        mockMvc.perform(create("rd-search-team", null)).andExpect(status().isUnauthorized());

        assertThat(count("workspace")).isEqualTo(workspacesBefore);
    }

    @Test
    void ac1APlatformAdminIsLetIn() throws Exception {
        mockMvc.perform(as(fixtures.signIn("zhang.wei"), get(WORKSPACES))).andExpect(status().isOk());
    }

    @Test
    void ac2TheListShowsEveryWorkspaceWithItsManagersMembersServiceAccountsAndCreationDate() throws Exception {
        mockMvc.perform(as(fixtures.signIn("zhang.wei"), get(WORKSPACES)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].name").value(AccessFixtures.RD))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$[0].managers.length()").value(1))
                .andExpect(jsonPath("$[0].managers[0].account").value("li.na"))
                .andExpect(jsonPath("$[0].managers[0].name").value("李娜"))
                .andExpect(jsonPath("$[0].memberCount").value(3))
                .andExpect(jsonPath("$[0].serviceAccountCount").value(0))
                .andExpect(jsonPath("$[0].createdAt").value("2026-11-03T09:00:00Z"))
                .andExpect(jsonPath("$[1].name").value(AccessFixtures.CS))
                .andExpect(jsonPath("$[1].managers[0].name").value("周婷"))
                .andExpect(jsonPath("$[1].memberCount").value(3))
                .andExpect(jsonPath("$[2].name").value(AccessFixtures.RISK))
                .andExpect(jsonPath("$[2].managers[0].name").value("孙浩"))
                .andExpect(jsonPath("$[2].memberCount").value(1));
    }

    @Test
    void ac2ArchivedWorkspacesComeAfterTheOthers() throws Exception {
        fixtures.setStatus(AccessFixtures.RD, "ARCHIVED");

        mockMvc.perform(as(fixtures.signIn("zhang.wei"), get(WORKSPACES)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name").value(
                        org.hamcrest.Matchers.contains(AccessFixtures.CS, AccessFixtures.RISK, AccessFixtures.RD)))
                .andExpect(jsonPath("$[2].status").value("ARCHIVED"));
    }

    @Test
    void ac3CreatingWithAFirstManagerAddsTheWorkspaceWithHerAsItsOnlyManager() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei");

        mockMvc.perform(as(zhangWei, create("rd-search-team", "zhao.min")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("rd-search-team"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.managers[0].account").value("zhao.min"))
                .andExpect(jsonPath("$.managers[0].name").value("赵敏"))
                .andExpect(jsonPath("$.memberCount").value(1));

        mockMvc.perform(as(zhangWei, get(WORKSPACES)))
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[3].name").value("rd-search-team"))
                .andExpect(jsonPath("$[3].managers[0].name").value("赵敏"))
                .andExpect(jsonPath("$[3].memberCount").value(1));
        assertThat(events.stream(WorkspaceCreated.class))
                .singleElement()
                .satisfies(created -> {
                    assertThat(created.workspaceName()).isEqualTo("rd-search-team");
                    assertThat(created.firstManagerAccount()).isEqualTo("zhao.min");
                    assertThat(created.operatorAccount()).isEqualTo("zhang.wei");
                });
    }

    @Test
    void ac3TheFirstManagerEntersTheNewWorkspaceAsManageOnHerNextSignIn() throws Exception {
        mockMvc.perform(as(fixtures.signIn("zhang.wei"),
                        create("rd-search-team", "zhao.min")))
                .andExpect(status().isCreated());

        String zhaoMin = fixtures.signIn("zhao.min");
        mockMvc.perform(as(zhaoMin, get(WORKSPACES + "/mine")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name").value(org.hamcrest.Matchers.contains("rd-search-team")));
        mockMvc.perform(as(zhaoMin, post("/opik/auth-session").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"workspaceName\":\"rd-search-team\",\"path\":\"/v1/private/retention/rules\","
                                + "\"requiredPermissions\":[\"workspace_settings_configure\"]}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user").value("zhao.min"))
                .andExpect(jsonPath("$.workspaceName").value("rd-search-team"));
    }

    @Test
    void ac4CreatingWithoutAFirstManagerLeavesTheWorkspaceWithNoManagerAndNoMembers() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei");

        mockMvc.perform(as(zhangWei, create("rd-search-team", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("rd-search-team"))
                .andExpect(jsonPath("$.managers").isEmpty())
                .andExpect(jsonPath("$.memberCount").value(0));

        mockMvc.perform(as(zhangWei, get(WORKSPACES)))
                .andExpect(jsonPath("$[3].name").value("rd-search-team"))
                .andExpect(jsonPath("$[3].managers").isEmpty());
        assertThat(count("workspace_member")).isEqualTo(7);
        assertThat(events.stream(WorkspaceCreated.class)).singleElement()
                .satisfies(created -> assertThat(created.firstManagerAccount()).isNull());
    }

    @ParameterizedTest(name = "AC-5: \"{0}\" is refused as not following the naming rule")
    @ValueSource(strings = {"ab", "Rd Search", "-search"})
    void ac5ANameBreakingTheRuleIsRefusedAndNothingIsAdded(String name) throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei");
        int workspacesBefore = count("workspace");

        mockMvc.perform(as(zhangWei, create(name, "zhao.min")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_WORKSPACE_NAME"));

        assertThat(count("workspace")).isEqualTo(workspacesBefore);
        assertThat(count("workspace_member")).isEqualTo(7);
        assertThat(events.stream(WorkspaceCreated.class)).isEmpty();
    }

    @Test
    void ac5TheNameOfAnExistingWorkspaceIsRefusedAndNothingIsAdded() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei");
        int workspacesBefore = count("workspace");

        mockMvc.perform(as(zhangWei, create(AccessFixtures.CS, "zhao.min")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WORKSPACE_NAME_TAKEN"));

        assertThat(count("workspace")).isEqualTo(workspacesBefore);
        assertThat(count("workspace_member")).isEqualTo(7);
        assertThat(events.stream(WorkspaceCreated.class)).isEmpty();
    }

    @Test
    void ac5TheNameOfAnArchivedWorkspaceCannotBeReusedEither() throws Exception {
        fixtures.setStatus(AccessFixtures.RISK, "ARCHIVED");
        int workspacesBefore = count("workspace");

        mockMvc.perform(as(fixtures.signIn("zhang.wei"), create(AccessFixtures.RISK, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WORKSPACE_NAME_TAKEN"));

        assertThat(count("workspace")).isEqualTo(workspacesBefore);
    }

    @ParameterizedTest(name = "AC-6: searching \"{0}\" for the first manager finds nobody")
    @ValueSource(strings = {"张伟", "zhang.wei"})
    void ac6TheFirstManagerSearchLeavesOutPlatformAdmins(String keyword) throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei");

        mockMvc.perform(as(zhangWei, get("/enterprise-api/directory/employees")
                        .param("q", keyword).param("excludePlatformAdmins", "true")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(as(zhangWei, get("/enterprise-api/directory/employees").param("q", keyword)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("张伟"));
    }

    @Test
    void ac6AnInitialPlatformAdminWhoNeverSignedInIsLeftOutToo() throws Exception {
        mockMvc.perform(as(fixtures.signIn("li.na"), get("/enterprise-api/directory/employees")
                        .param("q", "张伟").param("excludePlatformAdmins", "true")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(as(fixtures.signIn("li.na"), get("/enterprise-api/directory/employees")
                        .param("q", "搜索组").param("excludePlatformAdmins", "true")))
                .andExpect(jsonPath("$[*].name").value(org.hamcrest.Matchers.containsInAnyOrder("赵敏", "吴强")));
    }

    @ParameterizedTest(name = "AC-6: {0} sent as first manager refuses the whole creation")
    @ValueSource(strings = {"zhang.wei", "nobody.here"})
    void ac6APlatformAdminOrSomeoneOutsideTheDirectoryAsFirstManagerRefusesTheWholeCreation(String account)
            throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei");
        int workspacesBefore = count("workspace");

        mockMvc.perform(as(zhangWei, create("rd-search-team", account)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FIRST_MANAGER_NOT_ADMISSIBLE"));

        assertThat(count("workspace")).isEqualTo(workspacesBefore);
        assertThat(count("workspace_member")).isEqualTo(7);
        assertThat(events.stream(WorkspaceCreated.class)).isEmpty();
    }

    /** {@code POST /enterprise-api/workspaces}; a null first manager is left out of the body. */
    static MockHttpServletRequestBuilder create(String name, String firstManagerAccount) {
        String body = firstManagerAccount == null
                ? "{\"name\":\"" + name + "\"}"
                : "{\"name\":\"" + name + "\",\"firstManagerAccount\":\"" + firstManagerAccount + "\"}";
        return post(WORKSPACES).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    static MockHttpServletRequestBuilder as(String sessionToken, MockHttpServletRequestBuilder request) {
        return request.cookie(new Cookie("sessionToken", sessionToken));
    }

    int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }
}
