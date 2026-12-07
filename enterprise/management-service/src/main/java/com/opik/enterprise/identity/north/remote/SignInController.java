package com.opik.enterprise.identity.north.remote;

import com.opik.enterprise.identity.domain.user.Principal;
import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.north.local.SignInResult;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

/** Browser entry points of sign-in through the identity source ("Sign in with company account"). */
@RestController
@RequestMapping("/enterprise-api/auth")
class SignInController {

    static final String STATE_COOKIE = "enterpriseSignInState";
    static final String RETURN_TO_COOKIE = "enterpriseSignInReturnTo";
    static final String ACCOUNT_DISABLED_PAGE = "/account-disabled";

    private final IdentityAppService identity;
    private final SessionCookies cookies;

    SignInController(IdentityAppService identity, SessionCookies cookies) {
        this.identity = identity;
        this.cookies = cookies;
    }

    @GetMapping("/sign-in")
    ResponseEntity<Void> signIn(@RequestParam(name = "account", required = false) String accountHint,
            @RequestParam(name = "returnTo", required = false) String returnTo) {
        String state = UUID.randomUUID().toString();
        ResponseCookie comeBackTo = ReturnTo.isSafe(returnTo)
                ? cookies.returnTo(returnTo) : cookies.clearReturnTo();
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(identity.signInPage(state, accountHint))
                .header(HttpHeaders.SET_COOKIE, cookies.signInState(state).toString())
                .header(HttpHeaders.SET_COOKIE, comeBackTo.toString())
                .build();
    }

    @GetMapping("/callback")
    ResponseEntity<Void> callback(@RequestParam Map<String, String> parameters,
            @CookieValue(name = STATE_COOKIE, required = false) String expectedState,
            @CookieValue(name = RETURN_TO_COOKIE, required = false) String returnTo) {
        ResponseEntity.BodyBuilder response = ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.SET_COOKIE, cookies.clearSignInState().toString())
                .header(HttpHeaders.SET_COOKIE, cookies.clearReturnTo().toString());
        if (!sameState(expectedState, parameters.get("state"))) {
            return response.location(loginPageWithError("state")).build();
        }
        SignInResult result = identity.signIn(parameters);
        if (result instanceof SignInResult.SignedIn signedIn) {
            return response.header(HttpHeaders.SET_COOKIE, cookies.session(signedIn.sessionToken()).toString())
                    .location(URI.create(ReturnTo.orHome(ReturnTo.fromCookieValue(returnTo))))
                    .build();
        }
        SignInResult.Reason reason = ((SignInResult.Refused) result).reason();
        if (reason == SignInResult.Reason.DISABLED) {
            return response.header(HttpHeaders.SET_COOKIE, cookies.clearSession().toString())
                    .location(URI.create(ACCOUNT_DISABLED_PAGE))
                    .build();
        }
        return response.location(loginPageWithError(reason.name())).build();
    }

    /** What the login page may offer before anyone is signed in. */
    @GetMapping("/sign-in-options")
    SignInOptions signInOptions() {
        return new SignInOptions(identity.builtInAdminEnabled());
    }

    /** Built-in admin sign-in: 403 when the account is switched off, 401 on a wrong username or password. */
    @PostMapping("/local-login")
    ResponseEntity<?> localLogin(@RequestBody LocalLoginRequest request) {
        SignInResult result = identity.signInAsBuiltInAdmin(request.username(), request.password());
        if (result instanceof SignInResult.SignedIn signedIn) {
            return ResponseEntity.ok()
                    .header(HttpHeaders.SET_COOKIE, cookies.session(signedIn.sessionToken()).toString())
                    .body(PrincipalResponse.of(signedIn.principal()));
        }
        SignInResult.Reason reason = ((SignInResult.Refused) result).reason();
        HttpStatus status = reason == SignInResult.Reason.BUILT_IN_ADMIN_DISABLED
                ? HttpStatus.FORBIDDEN : HttpStatus.UNAUTHORIZED;
        return ResponseEntity.status(status).body(new ErrorResponse(reason.name()));
    }

    /**
     * Who is signed in; 401 otherwise. A session ended by deactivating its owner is answered 401 with
     * {@code ACCOUNT_DEACTIVATED}, so the browser holding it shows the "account deactivated" page (US-USR-03 AC-3).
     */
    @GetMapping("/me")
    ResponseEntity<?> me(@CookieValue(name = SessionCookies.SESSION_COOKIE, required = false) String sessionToken) {
        return identity.whoAmI(sessionToken)
                .<ResponseEntity<?>>map(principal -> ResponseEntity.ok(PrincipalResponse.of(principal)))
                .orElseGet(() -> identity.endedByDeactivation(sessionToken)
                        ? ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ErrorResponse("ACCOUNT_DEACTIVATED"))
                        : ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }

    /** Signing out ends the session server-side and clears the cookie; 401 without a live session. */
    @PostMapping("/sign-out")
    ResponseEntity<Void> signOut(
            @CookieValue(name = SessionCookies.SESSION_COOKIE, required = false) String sessionToken) {
        if (!identity.signOut(sessionToken)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookies.clearSession().toString())
                .build();
    }

    private static boolean sameState(String expected, String actual) {
        return expected != null && actual != null && MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
    }

    private static URI loginPageWithError(String reason) {
        return UriComponentsBuilder.fromPath("/login")
                .queryParam("signInError", reason.toLowerCase())
                .build().toUri();
    }

    record SignInOptions(boolean builtInAdminEnabled) {
    }

    record LocalLoginRequest(String username, String password) {

        @Override
        public String toString() {
            return "LocalLoginRequest[username=" + username + ", password=***]";
        }
    }

    record ErrorResponse(String code) {
    }

    record PrincipalResponse(String account, String name, String department, String platformRole) {

        static PrincipalResponse of(Principal principal) {
            return new PrincipalResponse(principal.account(), principal.name(), principal.department(),
                    principal.platformRole().name());
        }
    }
}
