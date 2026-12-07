package com.opik.enterprise.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.List;
import java.util.Set;

/**
 * Design §3.1.4 as executable rules, parameterised by the root package so the same rules can be proven against
 * violating fixtures ({@link ArchitectureRulesSelfTest}) and enforced on the production code
 * ({@link ArchitectureRulesTest}).
 * <p>
 * The four rules: (1) an aggregate depends on no other package; (2) {@code domain} only knows its own module's
 * {@code south/port}; (3) another module is reached only from {@code south}, and only through its {@code pl} and
 * {@code north/local}; (4) the only module edges are {@code workspace -> identity} and {@code audit -> pl} of the
 * other two. Exceptions: {@code north/remote} may use an emitter's {@code pl} events; {@code shared} is usable by
 * everyone and itself depends on no business module.
 */
final class ArchitectureRules {

    private static final Set<String> BUSINESS_MODULES = Set.of("workspace", "identity", "audit", "usage");
    private static final String SHARED = "shared";

    private ArchitectureRules() {
    }

    static List<ArchRule> all(String root) {
        return List.of(
                aggregatesDependOnNothingElse(root),
                domainOnlyKnowsItsOwnSouthPort(root),
                crossModuleAccessOnlyFromSouthThroughPlOrNorthLocal(root),
                moduleDependenciesFollowTheAllowedEdges(root),
                sharedDependsOnNoBusinessModule(root));
    }

    static ArchRule aggregatesDependOnNothingElse(String root) {
        return classes().that(are(root, "an aggregate", Location::isInAggregate))
                .should(onlyDependOn(root, "java, its own aggregate or shared",
                        (origin, target) -> target.isJava()
                                || target.isShared()
                                || target.sameModuleAs(origin) && target.isInSameAggregateAs(origin)))
                .allowEmptyShould(true)
                .as("Rule 1: an aggregate does not depend on any other package");
    }

    static ArchRule domainOnlyKnowsItsOwnSouthPort(String root) {
        return classes().that(are(root, "in domain", origin -> origin.isIn("domain")))
                .should(onlyDependOn(root, "java, its own domain, its own south/port or shared",
                        (origin, target) -> target.isJava()
                                || target.isShared()
                                || target.sameModuleAs(origin)
                                && (target.isIn("domain") || target.isIn("south.port"))))
                .allowEmptyShould(true)
                .as("Rule 2: domain only depends on its own module's south/port");
    }

    static ArchRule crossModuleAccessOnlyFromSouthThroughPlOrNorthLocal(String root) {
        return classes().that(are(root, "in a business module", Location::isInBusinessModule))
                .should(onlyDependOn(root, "another module only from south via pl or north/local",
                        (origin, target) -> !target.isInBusinessModule()
                                || target.sameModuleAs(origin)
                                || origin.isIn("south") && (target.isIn("pl") || target.isIn("north.local"))
                                || origin.isIn("north.remote") && target.isIn("pl")))
                .allowEmptyShould(true)
                .as("Rule 3: another module is reached only from south, through its pl and north/local");
    }

    static ArchRule moduleDependenciesFollowTheAllowedEdges(String root) {
        return classes().that(are(root, "in a business module", Location::isInBusinessModule))
                .should(onlyDependOn(root, "workspace -> identity, audit -> pl of workspace/identity",
                        (origin, target) -> !target.isInBusinessModule()
                                || target.sameModuleAs(origin)
                                || origin.module().equals("workspace") && target.module().equals("identity")
                                || origin.module().equals("audit") && target.isIn("pl")
                                && Set.of("workspace", "identity").contains(target.module())))
                .allowEmptyShould(true)
                .as("Rule 4: module edges are only workspace -> identity and audit -> pl events");
    }

    static ArchRule sharedDependsOnNoBusinessModule(String root) {
        return classes().that(are(root, "in shared", Location::isShared))
                .should(onlyDependOn(root, "no business module",
                        (origin, target) -> !target.isInBusinessModule()))
                .allowEmptyShould(true)
                .as("Exception 2: shared depends on no business module");
    }

    private interface Allowed {
        boolean test(Location origin, Location target);
    }

    private static DescribedPredicate<JavaClass> are(String root, String description,
            java.util.function.Predicate<Location> predicate) {
        return DescribedPredicate.describe(description, javaClass -> predicate.test(Location.of(root, javaClass)));
    }

    private static ArchCondition<JavaClass> onlyDependOn(String root, String description, Allowed allowed) {
        return new ArchCondition<>("only depend on " + description) {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                Location origin = Location.of(root, javaClass);
                for (Dependency dependency : javaClass.getDirectDependenciesFromSelf()) {
                    Location target = Location.of(root, dependency.getTargetClass());
                    if (!allowed.test(origin, target)) {
                        events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                    }
                }
            }
        };
    }

    /** Where a class sits: its business module (or shared) and the layer path inside it. */
    private record Location(String packageName, boolean primitive, String module, String path) {

        static Location of(String root, JavaClass javaClass) {
            JavaClass base = javaClass.getBaseComponentType();
            boolean isPrimitive = base.isPrimitive();
            String pkg = base.getPackageName();
            if (!pkg.startsWith(root + ".")) {
                return new Location(pkg, isPrimitive, "", "");
            }
            String relative = pkg.substring(root.length() + 1);
            int dot = relative.indexOf('.');
            return dot < 0
                    ? new Location(pkg, isPrimitive, relative, "")
                    : new Location(pkg, isPrimitive, relative.substring(0, dot), relative.substring(dot + 1));
        }

        boolean isJava() {
            return primitive || packageName.equals("java") || packageName.startsWith("java.");
        }

        boolean isShared() {
            return module.equals(SHARED);
        }

        boolean isInBusinessModule() {
            return BUSINESS_MODULES.contains(module);
        }

        boolean sameModuleAs(Location other) {
            return isInBusinessModule() && module.equals(other.module);
        }

        boolean isIn(String layer) {
            return isInBusinessModule() && (path.equals(layer) || path.startsWith(layer + "."));
        }

        boolean isInAggregate() {
            return isIn("domain") && !path.equals("domain");
        }

        boolean isInSameAggregateAs(Location other) {
            return aggregate().equals(other.aggregate());
        }

        private String aggregate() {
            String[] parts = path.split("\\.");
            return parts.length > 1 && parts[0].equals("domain") ? parts[1] : "";
        }
    }
}
