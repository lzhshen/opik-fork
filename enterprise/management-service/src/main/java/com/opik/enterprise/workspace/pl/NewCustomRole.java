package com.opik.enterprise.workspace.pl;

import java.util.List;

/**
 * A custom role as a platform admin saves it, new ({@code createCustomRole}) or changed ({@code reviseCustomRole}):
 * its name and description as typed, {@code baseRole} the id of
 * Write, Annotate or Read, and the permission names {@code added} to or {@code removed} from that base role. A copy of
 * another role arrives the same way, prefilled by the page.
 */
public record NewCustomRole(String name, String description, String baseRole, List<String> added,
        List<String> removed) {

    public NewCustomRole {
        added = added == null ? List.of() : List.copyOf(added);
        removed = removed == null ? List.of() : List.copyOf(removed);
    }
}
