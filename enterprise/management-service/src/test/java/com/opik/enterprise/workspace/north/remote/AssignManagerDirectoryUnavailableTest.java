package com.opik.enterprise.workspace.north.remote;

import static com.opik.enterprise.workspace.north.remote.AssignManagerTest.assign;
import static com.opik.enterprise.workspace.north.remote.WorkspacesTest.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.south.adapter.StubEmployeeDirectoryAdapter;
import java.util.List;
import java.util.Map;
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
 * US-WS-02 with the directory down (CAP-DIR): who the person to appoint is cannot be checked, so the appointment is
 * refused with 503 and no membership changes.
 */
@SpringBootTest(properties = {"enterprise.identity.directory=stub",
        "enterprise.identity.initial-platform-admins=zhang.wei"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class AssignManagerDirectoryUnavailableTest {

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
        fixtures.workspace(AssignManagerTest.SEARCH, "ACTIVE", "2026-12-07 08:00:00");
    }

    @AfterEach
    void restore() {
        stubDirectory.makeUnavailable(false);
    }

    @Test
    void theAppointmentIsRefusedWith503AndNothingChanges() throws Exception {
        String zhangWei = fixtures.signIn("zhang.wei");
        stubDirectory.makeUnavailable(true);
        List<Map<String, Object>> before = members();

        mockMvc.perform(as(zhangWei, assign(AssignManagerTest.SEARCH, "gao.peng")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("DIRECTORY_UNAVAILABLE"));
        mockMvc.perform(as(zhangWei, assign(AccessFixtures.RD, "wang.lei")))
                .andExpect(status().isServiceUnavailable());

        assertThat(members()).isEqualTo(before);
    }

    List<Map<String, Object>> members() {
        return jdbc.queryForList("SELECT workspace_id, account, role_id, joined_at FROM workspace_member"
                + " ORDER BY workspace_id, account");
    }
}
