package com.opik.enterprise.identity.north.local;

import java.time.Duration;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Deployment settings for sessions and enrolment.
 *
 * @param sessionTtl            how long a session stays alive after sign-in
 * @param initialPlatformAdmins accounts that become platform admins on their first sign-in (Q5)
 */
@ConfigurationProperties("enterprise.identity")
public record IdentityProperties(@DefaultValue("8h") Duration sessionTtl, Set<String> initialPlatformAdmins) {

    public IdentityProperties {
        initialPlatformAdmins = initialPlatformAdmins == null ? Set.of()
                : Set.copyOf(initialPlatformAdmins.stream().map(String::trim)
                        .filter(account -> !account.isEmpty()).toList());
    }
}
