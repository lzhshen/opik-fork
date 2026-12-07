package com.opik.enterprise.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Design §3.1.4: the four dependency rules and two exceptions, checked against the management service build. */
class ArchitectureRulesTest {

    private static final String ROOT = "com.opik.enterprise";

    private static JavaClasses productionClasses;

    @BeforeAll
    static void importProductionClasses() {
        productionClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(ROOT);
    }

    static Stream<ArchRule> rules() {
        return ArchitectureRules.all(ROOT).stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rules")
    void productionCodeObeys(ArchRule rule) {
        rule.check(productionClasses);
    }

    @Test
    void everyBoundedContextAndSharedPackageIsPresent() {
        Stream.of("workspace", "identity", "audit", "usage", "shared").forEach(module ->
                assertThat(productionClasses.containPackage(ROOT + "." + module))
                        .as("package %s.%s", ROOT, module)
                        .isTrue());
    }
}
