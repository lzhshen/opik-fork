package com.opik.enterprise.shared;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Where a request came from, for the audit trail: the first address of {@code X-Forwarded-For} when the request went
 * through the proxy, else the peer address.
 */
public final class SourceIp {

    private static final String FORWARDED_FOR = "X-Forwarded-For";

    private SourceIp() {
    }

    public static String of(HttpServletRequest request) {
        String forwarded = request.getHeader(FORWARDED_FOR);
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    /**
     * The address of the request this thread is serving; null outside one. Only meaningful on the request's own
     * thread: anything handed to another thread must take the address along.
     */
    public static String ofCurrentRequest() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? of(attributes.getRequest())
                : null;
    }
}
