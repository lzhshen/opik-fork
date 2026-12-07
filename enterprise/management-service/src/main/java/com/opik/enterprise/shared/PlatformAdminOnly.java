package com.opik.enterprise.shared;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares on an entry point (a controller method or class) that only a platform admin may call it. The entry check
 * answers 401 without a live session and 403 for anyone else, before the entry point runs; the entry point then finds
 * the {@link Operator} in the request attribute {@link Operator#REQUEST_ATTRIBUTE}.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface PlatformAdminOnly {
}
