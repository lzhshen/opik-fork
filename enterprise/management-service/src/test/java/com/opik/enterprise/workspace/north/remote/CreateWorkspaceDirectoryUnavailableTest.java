package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.WorkspacesTest.as;
import static com.opik.enterprise.workspace.north.remote.WorkspacesTest.create;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.south.adapter.StubEmployeeDirectoryAdapter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * US-WS-01 with the directory down (CAP-DIR): who the first manager is cannot be checked, so the creation is refused
 * with 503 and nothing is added; without a first manager there is nothing to check and the creation goes ahead. The
 * list still opens, with managers shown by account.
 */
@SpringBootTest(properties = {"enterprise.identity.directory=stub",
        "enterprise.identity.initial-platform-admins=zhang.wei"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class CreateWorkspaceDirectoryUnavailableTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    @Autowired
    StubEmployeeDirectoryAdapter stubDirectory;

    AccessFixtures fixtures;

    @BeforeEach
    void seed() {
        jdbc.update("DELETE FROM workspace_member");
        jdbc.update("DELETE FROM workspace");
        fixtures = new AccessFixtures(jdbc, identity);
        fixtures.seedWorkspaces();
        stubDirectory.makeUnavailable(true);
    }

    @AfterEach
    void restore() {
        stubDirectory.makeUnavailable(false);
    }

    @Test
    void withAFirstManagerTheCreationIsRefusedWith503AndNothingIsAdded() throws Exception {
        mockMvc.perform(as(fixtures.signIn("zhang.wei"), create("rd-search-team", "zhao.min")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("DIRECTORY_UNAVAILABLE"));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM workspace WHERE name = 'rd-search-team'", Integer.class))
                .isZero();
    }

    @Test
    void withoutAFirstManagerTheCreationGoesAhead() throws Exception {
        mockMvc.perform(as(fixtures.signIn("zhang.wei"), create("rd-search-team", null)))
                .andExpect(status().isCreated());
    }

    @Test
    void theListStillOpensWithManagersShownByAccount() throws Exception {
        mockMvc.perform(as(fixtures.signIn("zhang.wei"), get(WorkspacesTest.WORKSPACES)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].managers[0].account").value("li.na"))
                .andExpect(jsonPath("$[0].managers[0].name").value("li.na"));
    }
}
