package com.opik.enterprise.workspace.north.remote;

import static org.assertj.core.api.Assertions.assertThat;

import com.opik.enterprise.workspace.domain.role.Permission;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * AC-11 / opik-permission-mapping.md §7: rescans every endpoint of the Opik baseline in this repository. Every
 * permission name must be in the catalog, and every endpoint without a name must be in the address table with exactly
 * the methods Opik serves there. Anything extra fails, so an Opik upgrade cannot slip a new endpoint or a new method
 * on a known address past the access decision unnoticed.
 */
class OpikBaselineCompletenessTest {

    @Test
    void scannerSeesTheWholeBaseline() {
        var endpoints = OpikBaselineScanner.privateEndpoints();

        assertThat(endpoints).as("endpoints under /v1/private in Opik 2.4.0 (mapping §4)").hasSize(324);
        assertThat(endpoints.stream().filter(endpoint -> !endpoint.declaresPermissions()))
                .as("endpoints without a permission name (mapping §3)").hasSize(124);
    }

    @Test
    void everyPermissionNameOpikKnowsIsInTheCatalog() {
        Map<String, String> opikNames = OpikBaselineScanner.workspaceUserPermissions();

        assertThat(opikNames).as("WorkspaceUserPermission").hasSize(38);
        assertThat(opikNames.values()).allSatisfy(name ->
                assertThat(Permission.named(name)).as("catalog entry for %s", name).isPresent());
        assertThat(OpikBaselineScanner.privateEndpoints().stream()
                .flatMap(endpoint -> endpoint.permissionConstants().stream())
                .collect(Collectors.toSet()))
                .as("every name an endpoint declares is a WorkspaceUserPermission constant")
                .isSubsetOf(opikNames.keySet());
    }

    @Test
    void everyEndpointWithoutANameIsInTheAddressTableWithTheSameMethods() {
        Map<String, Set<String>> scanned = OpikBaselineScanner.privateEndpoints().stream()
                .filter(endpoint -> !endpoint.declaresPermissions())
                .collect(Collectors.groupingBy(OpikBaselineScanner.Endpoint::template, TreeMap::new,
                        Collectors.mapping(OpikBaselineScanner.Endpoint::method,
                                Collectors.toCollection(TreeSet::new))));
        Map<String, Set<String>> table = OpikAddressTable.baseline().addresses().stream()
                .collect(Collectors.toMap(address -> OpikBaselineScanner.normalize(address.template()),
                        address -> new TreeSet<>(address.methods()), (first, second) -> first, TreeMap::new));

        assertThat(table).as("address table vs. Opik baseline").isEqualTo(scanned);
        assertThat(OpikAddressTable.baseline().addresses()).as("one row per address").hasSize(table.size());
    }
}
