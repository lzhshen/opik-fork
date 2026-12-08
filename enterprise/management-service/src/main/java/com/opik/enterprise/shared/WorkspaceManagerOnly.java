package com.opik.enterprise.shared;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares on an entry point that only a manager of the workspace named by the path variable {@link #value()} (whoever
 * holds {@code member_manage} there) or a platform admin may call it; a platform admin is let in even when the
 * workspace is archived. The entry check answers 401 without a live session and 403 for anyone else, before the
 * entry point runs.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface WorkspaceManagerOnly {

    /** The path variable holding the workspace name. */
    String value() default "workspaceName";
}
