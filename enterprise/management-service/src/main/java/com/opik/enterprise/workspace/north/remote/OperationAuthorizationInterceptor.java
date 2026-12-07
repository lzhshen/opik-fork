package com.opik.enterprise.workspace.north.remote;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.opik.enterprise.shared.Operator;
import com.opik.enterprise.shared.PlatformAdminOnly;
import com.opik.enterprise.workspace.domain.Requirement;
import com.opik.enterprise.workspace.north.local.AccessAppService;
import com.opik.enterprise.workspace.pl.OperationAuthorization;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * {@code authorizeOperation} at the entry of every module: reads the identity an entry point declares with the
 * {@code shared} annotations, asks the access decision, and answers 401 or 403 itself so a refused request never
 * reaches the entry point (design §3.1.2).
 */
class OperationAuthorizationInterceptor implements HandlerInterceptor {

    private static final String SESSION_COOKIE = "sessionToken";

    private final AccessAppService access;
    private final ObjectMapper json;

    OperationAuthorizationInterceptor(AccessAppService access, ObjectMapper json) {
        this.access = access;
        this.json = json;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (!(handler instanceof HandlerMethod method) || !declaresPlatformAdminOnly(method)) {
            return true;
        }
        OperationAuthorization authorization = access.authorizeOperation(sessionToken(request),
                Requirement.platformAdmin());
        return switch (authorization.outcome()) {
            case ALLOWED -> {
                request.setAttribute(Operator.REQUEST_ATTRIBUTE,
                        new Operator(authorization.account(), authorization.platformAdmin()));
                yield true;
            }
            case UNAUTHENTICATED -> refuse(response, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Not authenticated");
            case FORBIDDEN -> refuse(response, HttpStatus.FORBIDDEN, "PLATFORM_ADMIN_ONLY",
                    "Only platform admins can do this");
        };
    }

    private static boolean declaresPlatformAdminOnly(HandlerMethod method) {
        return method.hasMethodAnnotation(PlatformAdminOnly.class)
                || method.getBeanType().isAnnotationPresent(PlatformAdminOnly.class);
    }

    private static String sessionToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        return cookies == null ? null : Arrays.stream(cookies)
                .filter(cookie -> SESSION_COOKIE.equals(cookie.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElse(null);
    }

    private boolean refuse(HttpServletResponse response, HttpStatus status, String code, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(response.getOutputStream(), Map.of("code", code, "message", message));
        return false;
    }
}
