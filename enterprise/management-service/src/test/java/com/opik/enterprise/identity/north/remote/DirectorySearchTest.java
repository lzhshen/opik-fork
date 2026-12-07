package com.opik.enterprise.identity.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

/** EN-02 AC-5: the local employee directory (seeded from the sample people) is searched by name, account or department. */
@SpringBootTest(properties = {
        "enterprise.identity.provider=stub",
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
}
