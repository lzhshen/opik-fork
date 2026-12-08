package com.opik.enterprise.audit.north.remote;

import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * The thread records of Opik callback refusals are written on, after Opik has its answer (ADR-0004). Bounded: when it
 * falls behind, a refusal is not recorded and an error is logged instead, never holding up the callback.
 */
@Configuration(proxyBeanMethods = false)
@EnableAsync
class AuditAsyncConfiguration {

    static final String EXECUTOR = "auditExecutor";

    private static final Logger LOG = LoggerFactory.getLogger(AuditAsyncConfiguration.class);

    @Bean(EXECUTOR)
    Executor auditExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(10_000);
        executor.setThreadNamePrefix("audit-");
        executor.setRejectedExecutionHandler((task, pool) ->
                LOG.error("Audit is falling behind; a callback refusal was not recorded"));
        executor.initialize();
        return executor;
    }
}
