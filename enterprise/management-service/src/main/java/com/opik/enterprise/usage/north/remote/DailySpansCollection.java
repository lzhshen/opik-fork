package com.opik.enterprise.usage.north.remote;

import com.opik.enterprise.usage.north.local.UsageAppService;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * The timed entry of usage: {@code collectDailySpans} once a day ({@code enterprise.usage.collect-cron}, UTC;
 * {@code -} turns it off) and once at startup, so missing days are filled without waiting for the next run.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class DailySpansCollection {

    private final UsageAppService usage;

    DailySpansCollection(UsageAppService usage) {
        this.usage = usage;
    }

    @EventListener(ApplicationReadyEvent.class)
    void collectAtStartup() {
        usage.collectDailySpans();
    }

    @Scheduled(cron = "${enterprise.usage.collect-cron:0 30 0 * * *}", zone = "UTC")
    void collectDaily() {
        usage.collectDailySpans();
    }
}
