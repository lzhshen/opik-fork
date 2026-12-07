package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.workspace.domain.Requirement;
import com.opik.enterprise.workspace.domain.role.Permission;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Opik endpoints that call back without any permission name, by address (opik-permission-mapping.md §3): each address
 * either needs one permission name (the declaration Opik left out, filled in here) or only needs membership. The
 * callback carries no HTTP method, so an address is recognised as a whole; the methods are recorded only so the
 * baseline guard can spot a method added on a known address. An address outside the table is not recognised.
 */
final class OpikAddressTable {

    static final String PREFIX = "/v1/private";

    private static final OpikAddressTable BASELINE = new OpikAddressTable(List.of(
            needs(Permission.TRACE_SPAN_THREAD_LOG, "/otel/v1/traces", "POST"),
            needs(Permission.TRACE_DELETE, "/traces/threads/delete", "POST"),
            member("/traces", "GET"),
            member("/traces/{id}", "GET")));

    private final List<Address> addresses;

    private OpikAddressTable(List<Address> addresses) {
        this.addresses = List.copyOf(addresses);
    }

    /** The table for the Opik baseline this service is built against (2.4.0). */
    static OpikAddressTable baseline() {
        return BASELINE;
    }

    List<Address> addresses() {
        return addresses;
    }

    /** What a callback without permission names needs at this request path; empty when the address is unknown. */
    Optional<Requirement> requirementFor(String path) {
        List<String> segments = segments(path);
        return addresses.stream()
                .filter(address -> address.matches(segments))
                .max(Comparator.comparing(Address::literalMask))
                .map(Address::requirement);
    }

    private static Address needs(Permission permission, String template, String... methods) {
        return new Address(PREFIX + template, Set.of(methods), Optional.of(permission));
    }

    private static Address member(String template, String... methods) {
        return new Address(PREFIX + template, Set.of(methods), Optional.empty());
    }

    private static List<String> segments(String path) {
        return List.of(path.replaceAll("^/+|/+$", "").split("/+"));
    }

    /**
     * One address: its path template ({@code {...}} matches any one segment), the HTTP methods Opik serves there
     * without a name, and the name it needs (none: membership is enough).
     */
    record Address(String template, Set<String> methods, Optional<Permission> permission) {

        Requirement requirement() {
            return permission.map(needed -> Requirement.permissions(Set.of(needed))).orElse(Requirement.member());
        }

        boolean matches(List<String> path) {
            List<String> pattern = segments(template);
            if (pattern.size() != path.size()) {
                return false;
            }
            for (int i = 0; i < pattern.size(); i++) {
                if (!isVariable(pattern.get(i)) && !pattern.get(i).equals(path.get(i))) {
                    return false;
                }
            }
            return true;
        }

        /**
         * Ranks matching addresses like JAX-RS does: the earlier a segment is literal rather than a variable, the more
         * specific the address ({@code /traces/threads/delete} over {@code /traces/{id}/...}).
         */
        String literalMask() {
            StringBuilder mask = new StringBuilder();
            segments(template).forEach(segment -> mask.append(isVariable(segment) ? '0' : '1'));
            return mask.toString();
        }

        private static boolean isVariable(String segment) {
            return segment.startsWith("{") && segment.endsWith("}");
        }
    }
}
