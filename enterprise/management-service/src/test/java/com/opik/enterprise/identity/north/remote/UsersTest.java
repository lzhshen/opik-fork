package com.opik.enterprise.identity.north.remote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.north.local.SignInResult;
import com.opik.enterprise.identity.pl.VerifiedEmployee;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-USR-01 through {@code GET /enterprise-api/users}: the admin console's list of everyone who ever signed in. Real
 * MySQL; the nine people of fixtures.md sign in like a real login, the five others stay in the directory only.
 */
@SpringBootTest(properties = {
        "enterprise.identity.provider=stub",
        "enterprise.identity.initial-platform-admins=zhang.wei",
        "enterprise.identity.directory=local",
        "enterprise.identity.directory-seed=classpath:directory/sample-employees.csv",
        "enterprise.identity.built-in-admin.enabled=true",
        "enterprise.identity.built-in-admin.password=" + UsersTest.ADMIN_PASSWORD})
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class UsersTest {

    static final String ADMIN_PASSWORD = "Adm1n-Pa55word";
    static final String USERS = "/enterprise-api/users";

    /** fixtures.md: the nine people who signed in, in the order they did. */
    static final List<VerifiedEmployee> SIGNED_IN = List.of(
            new VerifiedEmployee("zhang.wei", "张伟", "AI 平台部"),
            new VerifiedEmployee("li.na", "李娜", "研发 · Agent 组"),
            new VerifiedEmployee("wang.lei", "王磊", "研发 · Agent 组"),
            new VerifiedEmployee("liu.yang", "刘洋", "产品部"),
            new VerifiedEmployee("zhou.ting", "周婷", "客服部"),
            new VerifiedEmployee("chen.jing", "陈静", "客服部"),
            new VerifiedEmployee("sun.hao", "孙浩", "风控部"),
            new VerifiedEmployee("lin.yue", "林悦", "风控部"),
            new VerifiedEmployee("zhao.min", "赵敏", "研发 · 搜索组"));

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    IdentityAppService identity;

    Map<String, String> sessions;

    @BeforeEach
    void signInFixturesPeople() {
        // One Spring context shares the schema: everyone starts as never signed in.
        jdbc.update("DELETE FROM identity_session");
        jdbc.update("DELETE FROM identity_user");
        sessions = new java.util.HashMap<>();
        SIGNED_IN.forEach(employee -> sessions.put(employee.account(), identity.signIn(employee).token()));
    }

    @Test
    void withoutALiveSessionTheListIsRefusedWith401AndNothingChanges() throws Exception {
        int usersBefore = count("identity_user");
        int sessionsBefore = count("identity_session");

        mockMvc.perform(get(USERS)).andExpect(status().isUnauthorized());
        mockMvc.perform(as("not-a-session", get(USERS))).andExpect(status().isUnauthorized());

        assertThat(count("identity_user")).isEqualTo(usersBefore);
        assertThat(count("identity_session")).isEqualTo(sessionsBefore);
    }

    @Test
    void anOrdinaryMemberIsRefusedTheListWith403AndNothingChanges() throws Exception {
        int usersBefore = count("identity_user");
        int sessionsBefore = count("identity_session");

        mockMvc.perform(as(sessions.get("li.na"), get(USERS)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PLATFORM_ADMIN_ONLY"));

        assertThat(count("identity_user")).isEqualTo(usersBefore);
        assertThat(count("identity_session")).isEqualTo(sessionsBefore);
    }

    @Test
    void ac1APlatformAdminSeesTheNinePeopleWhoSignedInWithTheirDetails() throws Exception {
        String body = mockMvc.perform(as(sessions.get("zhang.wei"), get(USERS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(9))
                .andExpect(jsonPath("$[?(@.account=='zhang.wei')].name").value("张伟"))
                .andExpect(jsonPath("$[?(@.account=='zhang.wei')].department").value("AI 平台部"))
                .andExpect(jsonPath("$[?(@.account=='zhang.wei')].platformRole").value("PLATFORM_ADMIN"))
                .andExpect(jsonPath("$[?(@.account=='zhang.wei')].status").value("ACTIVE"))
                .andExpect(jsonPath("$[?(@.account=='li.na')].name").value("李娜"))
                .andExpect(jsonPath("$[?(@.account=='li.na')].department").value("研发 · Agent 组"))
                .andExpect(jsonPath("$[?(@.account=='li.na')].platformRole").value("MEMBER"))
                .andExpect(jsonPath("$[?(@.account=='li.na')].status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString();

        List<String> accounts = JsonPath.read(body, "$[*].account");
        assertThat(accounts).containsExactlyInAnyOrderElementsOf(
                SIGNED_IN.stream().map(VerifiedEmployee::account).toList());
        List<String> lastSignIns = JsonPath.read(body, "$[*].lastSignInAt");
        assertThat(lastSignIns).doesNotContainNull();
    }

    @Test
    void ac1TheBuiltInAdminIsNotListedEvenAfterSigningIn() throws Exception {
        assertThat(identity.signInAsBuiltInAdmin("admin", ADMIN_PASSWORD))
                .isInstanceOf(SignInResult.SignedIn.class);

        String body = mockMvc.perform(as(sessions.get("zhang.wei"), get(USERS)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        List<String> accounts = JsonPath.read(body, "$[*].account");
        assertThat(accounts).hasSize(9).doesNotContain("admin");
    }

    static Stream<Arguments> searches() {
        return Stream.of(
                Arguments.of("客服部", List.of("陈静", "周婷")),
                Arguments.of("李娜", List.of("李娜")),
                Arguments.of("ZHAO.min", List.of("赵敏")),
                Arguments.of("agent", List.of("李娜", "王磊")));
    }

    @ParameterizedTest(name = "AC-4: searching \"{0}\" leaves {1}")
    @MethodSource("searches")
    void ac4SearchesByNameAccountOrDepartmentIgnoringCase(String keyword, List<String> expectedNames)
            throws Exception {
        assertThat(namesFound(keyword)).containsExactlyInAnyOrderElementsOf(expectedNames);
    }

    @Test
    void ac2SomeoneInTheDirectoryWhoNeverSignedInIsNotListed() throws Exception {
        assertThat(identity.searchDirectory("吴强")).singleElement()
                .satisfies(employee -> assertThat(employee.neverSignedIn()).isTrue());

        assertThat(namesFound("吴强")).isEmpty();
        assertThat(namesFound("")).doesNotContain("吴强");
    }

    @Test
    void ac5ANewEmployeeAppearsAsAnActiveMemberAfterTheirFirstSignIn() throws Exception {
        assertThat(namesFound("高鹏")).isEmpty();

        identity.signIn(new VerifiedEmployee("gao.peng", "高鹏", "研发 · Agent 组"));

        mockMvc.perform(as(sessions.get("zhang.wei"), get(USERS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10))
                .andExpect(jsonPath("$[?(@.account=='gao.peng')].name").value("高鹏"))
                .andExpect(jsonPath("$[?(@.account=='gao.peng')].department").value("研发 · Agent 组"))
                .andExpect(jsonPath("$[?(@.account=='gao.peng')].platformRole").value("MEMBER"))
                .andExpect(jsonPath("$[?(@.account=='gao.peng')].status").value("ACTIVE"))
                .andExpect(jsonPath("$[?(@.account=='gao.peng')].lastSignInAt").isNotEmpty());
    }

    private List<String> namesFound(String keyword) throws Exception {
        String body = mockMvc.perform(as(sessions.get("zhang.wei"), get(USERS).param("q", keyword)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$[*].name");
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private static MockHttpServletRequestBuilder as(String sessionToken, MockHttpServletRequestBuilder request) {
        return request.cookie(new Cookie(BrowserSignIn.SESSION_COOKIE, sessionToken));
    }
}
