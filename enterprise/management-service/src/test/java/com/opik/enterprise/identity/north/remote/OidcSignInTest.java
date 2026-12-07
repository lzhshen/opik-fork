package com.opik.enterprise.identity.north.remote;

import static com.opik.enterprise.identity.north.remote.BrowserSignIn.queryParam;
import static org.assertj.core.api.Assertions.assertThat;

import com.opik.enterprise.MySqlTestcontainer;
import java.net.URI;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** EN-02 AC-1, example 「oidc」: with oidc configured, "Sign in with company account" goes to the provider. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MySqlTestcontainer.class)
class OidcSignInTest {

    static final String AUTHORIZATION_URI = "https://idp.example.test/authorize";
    static final String REDIRECT_URI = "http://localhost:5173/enterprise-api/auth/callback";

    static final FakeOidcProvider PROVIDER = new FakeOidcProvider();

    @Autowired
    MockMvc mockMvc;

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
}
