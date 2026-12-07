package com.opik.enterprise.identity.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.opik.enterprise.MySqlTestcontainer;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/**
 * EN-02 AC-5: the local employee directory (seeded from the sample people) is searched by name, account or department.
 * US-MEM-02 AC-4/AC-5: each hit tells whether they are a platform admin and whether they ever signed in.
 */
@SpringBootTest(properties = {
        "enterprise.identity.provider=stub",
        "enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=local",
        "enterprise.identity.directory-seed=classpath:directory/sample-employees.csv"})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class DirectorySearchTest {

    @Autowired
    MockMvc mockMvc;

    private Cookie session;

    @BeforeEach
    void signIn() throws Exception {
        BrowserSignIn browser = new BrowserSignIn(mockMvc);
        BrowserSignIn.Step start = browser.start("li.na");
        session = browser.callback(start.redirect(), start.cookies()).getCookie(BrowserSignIn.SESSION_COOKIE);
    }

    static Stream<Arguments> keywords() {
        return Stream.of(
                Arguments.of("搜索组", List.of("赵敏", "吴强")),
                Arguments.of("gao", List.of("高鹏")),
                Arguments.of("不存在的人", List.of()));
    }

    @ParameterizedTest(name = "searching \"{0}\" returns {1}")
    @MethodSource("keywords")
    void searchesByNameAccountOrDepartment(String keyword, List<String> expectedNames) throws Exception {
        String body = mockMvc.perform(get("/enterprise-api/directory/employees").param("q", keyword).cookie(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        List<String> names = JsonPath.read(body, "$[*].name");
        assertThat(names).containsExactlyInAnyOrderElementsOf(expectedNames);
    }

    @Test
    void refusesSearchingWithoutASession() throws Exception {
        mockMvc.perform(get("/enterprise-api/directory/employees").param("q", "gao"))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "US-MEM-02: searching \"{0}\" finds {1} with platformAdmin={2}, neverSignedIn={3}")
    @org.junit.jupiter.params.provider.CsvSource({
            "张伟, zhang.wei, true,  true",
            "高鹏, gao.peng,  false, true",
            "李娜, li.na,     false, false"})
    void usMem02EachHitTellsWhetherAPlatformAdminAndWhetherEverSignedIn(String keyword, String account,
            boolean platformAdmin, boolean neverSignedIn) throws Exception {
        mockMvc.perform(get("/enterprise-api/directory/employees").param("q", keyword).cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].account").value(account))
                .andExpect(jsonPath("$[0].platformAdmin").value(platformAdmin))
                .andExpect(jsonPath("$[0].neverSignedIn").value(neverSignedIn));
    }
}
