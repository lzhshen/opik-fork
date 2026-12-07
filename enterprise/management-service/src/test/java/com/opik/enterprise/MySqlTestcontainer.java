package com.opik.enterprise;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Southbound stand-in for the shared MySQL instance: a real MySQL 8.4 container, so Flyway runs against the real
 * dialect (no H2).
 */
@TestConfiguration(proxyBeanMethods = false)
public class MySqlTestcontainer {

    @Bean
    @ServiceConnection
    MySQLContainer<?> mysql() {
        return new MySQLContainer<>(DockerImageName.parse("mysql:8.4.2"))
                .withDatabaseName("opik_enterprise")
                // Same as the deployed DB_URL: instants are stored as UTC whatever the JVM's zone.
                .withUrlParam("connectionTimeZone", "UTC");
    }
}
