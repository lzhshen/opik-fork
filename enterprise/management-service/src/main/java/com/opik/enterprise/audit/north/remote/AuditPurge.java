package com.opik.enterprise.audit.north.remote;

import com.opik.enterprise.audit.north.local.AuditAppService;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * The timed entry of the audit trail (design §3.4): {@code purgeExpiredRecords} once a day
 * ({@code enterprise.audit.purge-cron}, UTC; {@code -} turns it off). The only way a record ever leaves the trail.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class AuditPurge {

    private final AuditAppService audit;

    AuditPurge(AuditAppService audit) {
        this.audit = audit;
    }

    @Scheduled(cron = "${enterprise.audit.purge-cron:0 0 1 * * *}", zone = "UTC")
    void purgeDaily() {
        audit.purgeExpiredRecords();
    }
}
