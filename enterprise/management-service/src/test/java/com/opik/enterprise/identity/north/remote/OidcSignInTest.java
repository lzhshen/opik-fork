package com.opik.enterprise.identity.north.remote;

import static com.opik.enterprise.identity.north.remote.BrowserSignIn.queryParam;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.opik.enterprise.MySqlTestcontainer;
import jakarta.servlet.http.Cookie;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * EN-02 AC-1, example 「oidc」: with oidc configured, "Sign in with company account" goes to the provider; and AC-7:
 * an employee signing in through OIDC for the first time joins the local directory.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
@SuppressWarnings("unchecked")
class OidcSignInTest {

    static final String AUTHORIZATION_URI = "https://idp.example.test/authorize";
    static final String REDIRECT_URI = "http://localhost:5173/enterprise-api/auth/callback";

    static final FakeOidcProvider PROVIDER = new FakeOidcProvider();

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbcTemplate;

    private BrowserSignIn browser;

    @DynamicPropertySource
    static void oidc(DynamicPropertyRegistry registry) {
        registry.add("enterprise.identity.provider", () -> "oidc");
        registry.add("enterprise.identity.oidc.authorization-uri", () -> AUTHORIZATION_URI);
        registry.add("enterprise.identity.oidc.token-uri", () -> PROVIDER.baseUrl() + "/token");
        registry.add("enterprise.identity.oidc.userinfo-uri", () -> PROVIDER.baseUrl() + "/userinfo");
        registry.add("enterprise.identity.oidc.client-id", () -> FakeOidcProvider.CLIENT_ID);
        registry.add("enterprise.identity.oidc.client-secret", () -> FakeOidcProvider.CLIENT_SECRET);
        registry.add("enterprise.identity.oidc.redirect-uri", () -> REDIRECT_URI);
    }

    @AfterAll
    static void stopProvider() {
        PROVIDER.close();
    }

    @BeforeEach
    void setUp() {
        browser = new BrowserSignIn(mockMvc);
    }

    @Test
    void sendsTheBrowserToTheOidcProvidersSignInPage() throws Exception {
        BrowserSignIn.Step start = browser.start(null);
        URI redirect = start.redirect();

        assertThat(redirect.getScheme() + "://" + redirect.getHost() + redirect.getPath()).isEqualTo(AUTHORIZATION_URI);
        assertThat(queryParam(redirect, "response_type")).isEqualTo("code");
        assertThat(queryParam(redirect, "client_id")).isEqualTo(FakeOidcProvider.CLIENT_ID);
        assertThat(queryParam(redirect, "redirect_uri")).isEqualTo(REDIRECT_URI);
        assertThat(queryParam(redirect, "scope")).contains("openid");
        assertThat(queryParam(redirect, "state")).isNotBlank();
        assertThat(start.cookies()).anySatisfy(cookie -> {
            assertThat(cookie.getValue()).isEqualTo(queryParam(redirect, "state"));
            assertThat(cookie.isHttpOnly()).isTrue();
        });
    }

    @Test
    void anEmployeeSigningInThroughOidcForTheFirstTimeJoinsTheLocalDirectory() throws Exception {
        jdbcTemplate.update("DELETE FROM identity_directory_employee WHERE account = 'he.fang'");
        Cookie searcher = signInThroughOidc("code-li-na",
                "{\"preferred_username\":\"li.na\",\"name\":\"李娜\",\"department\":\"研发 · Agent 组\"}");
        assertThat(searchNames(searcher, "何芳")).isEmpty();

        Cookie heFang = signInThroughOidc("code-he-fang",
                "{\"preferred_username\":\"he.fang\",\"name\":\"何芳\",\"department\":\"测试部\"}");

        assertThat(heFang).isNotNull();
        mockMvc.perform(get("/enterprise-api/auth/me").cookie(heFang))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account").value("he.fang"))
                .andExpect(jsonPath("$.name").value("何芳"))
                .andExpect(jsonPath("$.department").value("测试部"));
        String found = mockMvc.perform(get("/enterprise-api/directory/employees").param("q", "何芳").cookie(searcher))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat((List<String>) JsonPath.read(found, "$[*].account")).containsExactly("he.fang");
        assertThat((List<String>) JsonPath.read(found, "$[*].department")).containsExactly("测试部");
        assertThat(PROVIDER.tokenRequests()).allSatisfy(request -> assertThat(request).contains("code="));
    }

    @Test
    void aCodeTheProviderDoesNotAcceptOpensNoSessionAndEnrollsNobody() throws Exception {
        BrowserSignIn.Step start = browser.start(null);
        String state = queryParam(start.redirect(), "state");
        MockHttpServletResponse landed = browser.callback(
                URI.create("/enterprise-api/auth/callback?code=forged&state=" + state), start.cookies());

        assertThat(landed.getRedirectedUrl()).contains("signInError=rejected");
        assertThat(landed.getCookie(BrowserSignIn.SESSION_COOKIE)).isNull();
    }

    private Cookie signInThroughOidc(String code, String userinfo) throws Exception {
        PROVIDER.issueCode(code, userinfo);
        BrowserSignIn.Step start = browser.start(null);
        String state = queryParam(start.redirect(), "state");
        return browser.callback(URI.create("/enterprise-api/auth/callback?code=" + code + "&state=" + state),
                start.cookies()).getCookie(BrowserSignIn.SESSION_COOKIE);
    }

    private List<String> searchNames(Cookie session, String keyword) throws Exception {
        String body = mockMvc.perform(get("/enterprise-api/directory/employees").param("q", keyword).cookie(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$[*].name");
    }
}
