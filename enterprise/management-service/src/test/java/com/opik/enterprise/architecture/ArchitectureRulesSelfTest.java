package com.opik.enterprise.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.EvaluationResult;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The guard must bite: each fixture under {@code archfixture} breaks exactly one rule (or stays inside an
 * exception) and the rules must report it accordingly. Without this an over-permissive rule would pass silently.
 */
class ArchitectureRulesSelfTest {

    private static final String FIXTURES = "com.opik.enterprise.architecture.archfixture";

    static Stream<Arguments> violations() {
        return Stream.of(
                Arguments.of("aggregate depends on a sibling package",
                        "workspace.domain.workspace.AggregateUsingRole"),
                Arguments.of("aggregate depends on a framework",
                        "workspace.domain.workspace.AggregateUsingSpring"),
                Arguments.of("domain depends on own south adapter",
                        "workspace.domain.DomainServiceUsingAdapter"),
                Arguments.of("domain depends on another module",
                        "workspace.domain.DomainServiceUsingIdentity"),
                Arguments.of("cross-module call from north/local",
                        "workspace.north.local.AppServiceCallingIdentity"),
                Arguments.of("cross-module call into another module's domain",
                        "workspace.south.adapter.AdapterUsingIdentityDomain"),
                Arguments.of("identity depends on workspace",
                        "identity.south.adapter.AdapterCallingWorkspace"),
                Arguments.of("usage depends on identity",
                        "usage.south.UsageCallingIdentity"),
                Arguments.of("audit uses something other than pl",
                        "audit.north.remote.AuditUsingWorkspaceLocal"),
                Arguments.of("shared depends on a business module",
                        "shared.SharedUsingWorkspace"));
    }

    @ParameterizedTest(name = "rejects: {0}")
    @MethodSource("violations")
    void rejects(String scenario, String fixture) {
        assertThat(violationsOf(fixture)).as(scenario).isNotEmpty();
    }

    static Stream<Arguments> allowed() {
        return Stream.of(
                Arguments.of("workspace south calls identity north/local and pl",
                        "workspace.south.adapter.AdapterCallingIdentity"),
                Arguments.of("domain uses own south/port and shared",
                        "workspace.domain.DomainServiceUsingPort"),
                Arguments.of("exception 1: north/remote subscribes to an emitter's pl event",
                        "audit.north.remote.AuditSubscriber"),
                Arguments.of("exception 2: any module uses shared",
                        "usage.north.local.UsageUsingShared"));
    }

    @ParameterizedTest(name = "allows: {0}")
    @MethodSource("allowed")
    void allows(String scenario, String fixture) {
        assertThat(violationsOf(fixture)).as(scenario).isEmpty();
    }

    private static List<String> violationsOf(String fixture) {
        JavaClasses classes = new ClassFileImporter().importPackages(FIXTURES);
        String origin = FIXTURES + "." + fixture;
        return ArchitectureRules.all(FIXTURES).stream()
                .map(rule -> rule.evaluate(classes))
                .map(EvaluationResult::getFailureReport)
                .flatMap(report -> report.getDetails().stream())
                .filter(detail -> detail.contains("<" + origin + ">") || detail.contains("<" + origin + "."))
                .toList();
    }
}
