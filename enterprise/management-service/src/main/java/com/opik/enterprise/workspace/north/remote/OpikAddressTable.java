package com.opik.enterprise.workspace.north.remote;

import com.opik.enterprise.workspace.domain.Requirement;
import java.util.List;
import java.util.Optional;

/**
 * Opik endpoints that call back without any permission name, by address (opik-permission-mapping.md §3). The callback
 * carries no HTTP method, so an address is recognised as a whole. An address outside the table is not recognised.
 */
final class OpikAddressTable {

    private final List<Address> addresses;

    private OpikAddressTable(List<Address> addresses) {
        this.addresses = List.copyOf(addresses);
    }

    /** The table for the Opik baseline this service is built against. */
    static OpikAddressTable baseline() {
        return new OpikAddressTable(List.of());
    }

    /** What a callback without permission names needs at this request path; empty when the address is unknown. */
    Optional<Requirement> requirementFor(String path) {
        return Optional.empty();
    }

    record Address(String template) {
    }
}
