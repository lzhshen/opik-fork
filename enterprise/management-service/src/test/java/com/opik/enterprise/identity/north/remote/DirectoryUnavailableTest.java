package com.opik.enterprise.identity.north.remote;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.south.adapter.StubEmployeeDirectoryAdapter;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/** EN-02 AC-6: an unavailable directory is reported as such, never as "nobody found". */
@SpringBootTest(properties = {"enterprise.identity.provider=stub", "enterprise.identity.directory=stub"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class DirectoryUnavailableTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    StubEmployeeDirectoryAdapter stubDirectory;

    private Cookie session;

    @BeforeEach
    void signIn() throws Exception {
        BrowserSignIn browser = new BrowserSignIn(mockMvc);
        BrowserSignIn.Step start = browser.start("li.na");
        session = browser.callback(start.redirect(), start.cookies()).getCookie(BrowserSignIn.SESSION_COOKIE);
    }

    @AfterEach
    void restore() {
        stubDirectory.makeUnavailable(false);
    }

    @Test
    void theStubDirectoryAnswersTheSampleSearchWhileAvailable() throws Exception {
        mockMvc.perform(get("/enterprise-api/directory/employees").param("q", "gao").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("高鹏"));
    }

    @Test
    void reportsDirectoryUnavailableInsteadOfAnEmptyResult() throws Exception {
        stubDirectory.makeUnavailable(true);

        mockMvc.perform(get("/enterprise-api/directory/employees").param("q", "gao").cookie(session))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("DIRECTORY_UNAVAILABLE"))
                .andExpect(jsonPath("$[0]").doesNotExist());
    }
}
