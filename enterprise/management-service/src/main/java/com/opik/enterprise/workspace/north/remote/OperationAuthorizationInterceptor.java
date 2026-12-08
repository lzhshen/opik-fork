package com.opik.enterprise.workspace.north.remote;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.opik.enterprise.shared.Operator;
import com.opik.enterprise.shared.PlatformAdminOnly;
import com.opik.enterprise.shared.WorkspaceManagerOnly;
import com.opik.enterprise.shared.WorkspaceMemberOnly;
import com.opik.enterprise.workspace.domain.Requirement;
import com.opik.enterprise.workspace.domain.role.Permission;
import com.opik.enterprise.workspace.north.local.AccessAppService;
import com.opik.enterprise.workspace.pl.CallbackAuthorization;
import com.opik.enterprise.workspace.pl.OperationAuthorization;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

/**
 * {@code authorizeOperation} at the entry of every module: reads the identity an entry point declares with the
 * {@code shared} annotations, asks the access decision, and answers 401 or 403 itself so a refused request never
 * reaches the entry point (design §3.1.2).
 */
class OperationAuthorizationInterceptor implements HandlerInterceptor {

    private static final String SESSION_COOKIE = "sessionToken";
    private static final Requirement MANAGE_MEMBERS = Requirement.permissions(Set.of(Permission.MEMBER_MANAGE));

    private final AccessAppService access;
    private final ObjectMapper json;

    OperationAuthorizationInterceptor(AccessAppService access, ObjectMapper json) {
        this.access = access;
        this.json = json;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        WorkspaceMemberOnly memberOnly = method.getMethodAnnotation(WorkspaceMemberOnly.class);
        if (memberOnly != null) {
            return authorizeWorkspaceMember(request, response, memberOnly.value());
        }
        WorkspaceManagerOnly managerOnly = method.getMethodAnnotation(WorkspaceManagerOnly.class);
        if (managerOnly != null) {
            return authorizeWorkspaceManager(request, response, managerOnly.value());
        }
        if (!declaresPlatformAdminOnly(method)) {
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

    /** A platform admin first, as they read any workspace's records, archived or not; then the workspace's managers. */
    private boolean authorizeWorkspaceManager(HttpServletRequest request, HttpServletResponse response,
            String pathVariable) throws IOException {
        OperationAuthorization admin = access.authorizeOperation(sessionToken(request), Requirement.platformAdmin());
        return switch (admin.outcome()) {
            case ALLOWED -> true;
            case UNAUTHENTICATED -> refuse(response, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Not authenticated");
            case FORBIDDEN -> switch (access.authorizeSession(sessionToken(request),
                    workspaceName(request, pathVariable), MANAGE_MEMBERS).outcome()) {
                case ALLOWED -> true;
                case UNAUTHENTICATED -> refuse(response, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
                        "Not authenticated");
                case FORBIDDEN -> refuse(response, HttpStatus.FORBIDDEN, "WORKSPACE_MANAGER_ONLY",
                        "Only managers of this workspace can do this");
            };
        };
    }

    private boolean authorizeWorkspaceMember(HttpServletRequest request, HttpServletResponse response,
            String pathVariable) throws IOException {
        CallbackAuthorization authorization = access.authorizeSession(sessionToken(request),
                workspaceName(request, pathVariable), Requirement.member());
        return switch (authorization.outcome()) {
            case ALLOWED -> true;
            case UNAUTHENTICATED -> refuse(response, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Not authenticated");
            case FORBIDDEN -> refuse(response, HttpStatus.FORBIDDEN, "WORKSPACE_MEMBER_ONLY",
                    "Only members of this workspace can do this");
        };
    }

    private static String workspaceName(HttpServletRequest request, String pathVariable) {
        @SuppressWarnings("unchecked")
        Map<String, String> variables = (Map<String, String>) request.getAttribute(
                HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        return variables == null ? null : variables.get(pathVariable);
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
