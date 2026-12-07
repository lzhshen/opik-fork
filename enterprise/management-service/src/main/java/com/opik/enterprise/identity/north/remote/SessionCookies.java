package com.opik.enterprise.identity.north.remote;

import com.opik.enterprise.identity.north.local.IdentityProperties;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * The cookies sign-in writes. {@code sessionToken} is shared with Opik on the same origin (ADR-0001) and is
 * HttpOnly so page scripts never see it.
 */
@Component
class SessionCookies {

    static final String SESSION_COOKIE = "sessionToken";
    private static final Duration SIGN_IN_STATE_TTL = Duration.ofMinutes(10);

    private final Duration sessionTtl;
    private final boolean secure;

    SessionCookies(IdentityProperties properties,
            @Value("${enterprise.identity.secure-cookies:false}") boolean secure) {
        this.sessionTtl = properties.sessionTtl();
        this.secure = secure;
    }

    ResponseCookie session(String token) {
        return cookie(SESSION_COOKIE, token, "/", sessionTtl);
    }

    ResponseCookie clearSession() {
        return cookie(SESSION_COOKIE, "", "/", Duration.ZERO);
    }

    ResponseCookie signInState(String state) {
        return cookie(SignInController.STATE_COOKIE, state, "/enterprise-api/auth", SIGN_IN_STATE_TTL);
    }

    ResponseCookie clearSignInState() {
        return cookie(SignInController.STATE_COOKIE, "", "/enterprise-api/auth", Duration.ZERO);
    }

    ResponseCookie returnTo(String path) {
        return cookie(SignInController.RETURN_TO_COOKIE, ReturnTo.toCookieValue(path), "/enterprise-api/auth", SIGN_IN_STATE_TTL);
    }

    ResponseCookie clearReturnTo() {
        return cookie(SignInController.RETURN_TO_COOKIE, "", "/enterprise-api/auth", Duration.ZERO);
    }

    private ResponseCookie cookie(String name, String value, String path, Duration maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path(path)
                .maxAge(maxAge)
                .build();
    }
}
