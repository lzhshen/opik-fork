package com.opik.enterprise.identity.south.adapter;

import com.opik.enterprise.identity.south.port.EmployeeDirectoryPort;
import com.opik.enterprise.identity.south.port.EmployeeProfile;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

/**
 * Picks the employee-directory adapter named by {@code enterprise.identity.directory} and, for the local directory,
 * imports the seed file named by {@code enterprise.identity.directory-seed} at startup (Q2).
 */
@Configuration(proxyBeanMethods = false)
public class EmployeeDirectoryConfiguration {

    @Bean
    EmployeeDirectoryPort employeeDirectory(
            @Value("${enterprise.identity.directory:local}") EmployeeDirectoryKind kind, DirectoryMapper mapper) {
        return switch (kind) {
            case LOCAL -> new LocalEmployeeDirectoryAdapter(mapper);
            case STUB -> new StubEmployeeDirectoryAdapter();
        };
    }

    @Bean
    ApplicationRunner importDirectorySeed(EmployeeDirectoryPort directory,
            @Value("${enterprise.identity.directory-seed:}") Resource seed) {
        return arguments -> {
            if (seed == null || !seed.exists() || !(directory instanceof LocalEmployeeDirectoryAdapter)) {
                return;
            }
            readSeed(seed).forEach(directory::enlist);
        };
    }

    /** One employee per line: {@code account,name,department}; blank lines and {@code #} comments are skipped. */
    private static java.util.List<EmployeeProfile> readSeed(Resource seed) {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(seed.getInputStream(), StandardCharsets.UTF_8))) {
            return reader.lines()
                    .map(String::strip)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .map(line -> line.split(",", 3))
                    .map(fields -> new EmployeeProfile(fields[0].strip(), fields[1].strip(), fields[2].strip()))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the employee directory seed " + seed, e);
        }
    }
}
