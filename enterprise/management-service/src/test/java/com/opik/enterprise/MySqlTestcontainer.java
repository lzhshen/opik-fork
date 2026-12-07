package com.opik.enterprise;

import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.autoconfigure.jdbc.JdbcConnectionDetails;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Southbound stand-in for the shared MySQL instance: a JVM-wide singleton MySQL 8.4 container so Flyway runs against
 * the real dialect (no H2) without paying a ~6s container cold start for every Spring test context. Each Spring
 * context receives its own isolated database schema on the shared server.
 */
@TestConfiguration(proxyBeanMethods = false)
public class MySqlTestcontainer {

    private static final AtomicInteger SCHEMA_SEQ = new AtomicInteger(0);

    private static final MySQLContainer<?> SHARED_MYSQL = new MySQLContainer<>(DockerImageName.parse("mysql:8.4.2"))
            .withUsername("root")
            .withDatabaseName("opik_enterprise")
            .withCommand("--max-connections=500");

    static {
        SHARED_MYSQL.start();
    }

    @Bean
    JdbcConnectionDetails mysqlConnectionDetails() {
        String dbName = "opik_enterprise_" + SCHEMA_SEQ.incrementAndGet();
        String jdbcUrl = "jdbc:mysql://" + SHARED_MYSQL.getHost() + ":" + SHARED_MYSQL.getFirstMappedPort()
                + "/" + dbName + "?createDatabaseIfNotExist=true&connectionTimeZone=UTC";
        return new JdbcConnectionDetails() {
            @Override
            public String getUsername() {
                return "root";
            }

            @Override
            public String getPassword() {
                return SHARED_MYSQL.getPassword();
            }

            @Override
            public String getJdbcUrl() {
                return jdbcUrl;
            }
        };
    }
}
