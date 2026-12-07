package com.opik.enterprise.usage.south;

import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Picks the CAP-USAGE adapter named by {@code enterprise.usage.source}. */
@Configuration(proxyBeanMethods = false)
class UsageSourceConfiguration {

    @Bean
    UsageSource usageSource(@Value("${enterprise.usage.source:unavailable}") UsageSourceKind kind, Clock clock) {
        return switch (kind) {
            case STUB -> new StubUsageSource(clock);
            case UNAVAILABLE -> new UnavailableUsageSource();
        };
    }
}
