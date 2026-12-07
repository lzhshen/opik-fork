package com.opik.enterprise.identity.north.remote;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.net.URI;
import java.util.Optional;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Plays the browser through "Sign in with company account": open the sign-in entry, follow the redirect the
 * identity source sends back to our callback, and keep whatever cookies the service set on the way.
 */
final class BrowserSignIn {

    static final String SESSION_COOKIE = "sessionToken";

    private final MockMvc mockMvc;

    BrowserSignIn(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    /** Clicks the button; returns the redirect the browser is sent to plus the cookies set on it. */
    Step start(String accountHint) throws Exception {
        var request = get("/enterprise-api/auth/sign-in");
        if (accountHint != null) {
            request = request.param("account", accountHint);
        }
        MockHttpServletResponse response = mockMvc.perform(request)
                .andExpect(status().isFound())
                .andReturn().getResponse();
        return new Step(URI.create(response.getRedirectedUrl()), response.getCookies());
    }

    /** Lands on our callback with the given query (what the identity source appends) and the cookies from start. */
    MockHttpServletResponse callback(URI callback, Cookie... cookies) throws Exception {
        var request = get(callback.getRawPath() + "?" + Optional.ofNullable(callback.getRawQuery()).orElse(""));
        if (cookies.length > 0) {
            request = request.cookie(cookies);
        }
        return mockMvc.perform(request).andReturn().getResponse();
    }

    static String queryParam(URI uri, String name) {
        return UriComponentsBuilder.fromUri(uri).build().getQueryParams().getFirst(name);
    }

    record Step(URI redirect, Cookie[] cookies) {
    }
}
