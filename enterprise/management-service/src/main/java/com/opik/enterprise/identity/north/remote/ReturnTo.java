package com.opik.enterprise.identity.north.remote;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Where the browser goes back to after signing in: only a path on this site, never another host, never the login
 * page itself. Anything else lands on {@code /} (the page after sign-in otherwise belongs to US-AUTH-02).
 */
final class ReturnTo {

    static final String HOME = "/";

    private ReturnTo() {
    }

    static String orHome(String candidate) {
        return isSafe(candidate) ? candidate : HOME;
    }

    static boolean isSafe(String candidate) {
        if (candidate == null || candidate.isEmpty() || candidate.length() > 2048) {
            return false;
        }
        if (candidate.charAt(0) != '/' || candidate.startsWith("//") || candidate.indexOf('\\') >= 0) {
            return false;
        }
        if (candidate.chars().anyMatch(c -> c < 0x20 || c == 0x7f)) {
            return false;
        }
        return parsesAsLocalPath(candidate) && !isLoginPage(candidate);
    }

    /** The cookie carries the path percent-encoded, since paths may hold characters cookies cannot ({@code ;,}). */
    static String toCookieValue(String path) {
        return URLEncoder.encode(path, StandardCharsets.UTF_8);
    }

    static String fromCookieValue(String value) {
        if (value == null) {
            return null;
        }
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static boolean parsesAsLocalPath(String candidate) {
        try {
            URI uri = new URI(candidate);
            return uri.getScheme() == null && uri.getRawAuthority() == null;
        } catch (URISyntaxException e) {
            return false;
        }
    }

    private static boolean isLoginPage(String path) {
        return path.equals("/login") || path.startsWith("/login?") || path.startsWith("/login/")
                || path.startsWith("/login#");
    }
}
