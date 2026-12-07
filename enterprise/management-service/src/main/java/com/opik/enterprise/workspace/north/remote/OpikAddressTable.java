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

    /**
     * Opik 2.4.0 (commit {@code 07eff64ca}): the 124 endpoints under {@code /v1/private} without
     * {@code @RequiredPermissions}, merged into 105 addresses. Kept equal to the baseline by
     * {@code OpikBaselineCompletenessTest}.
     */
    private static final OpikAddressTable BASELINE = new OpikAddressTable(List.of(
            // §3.1 — 39 addresses that need a permission name
            needs(Permission.TRACE_SPAN_THREAD_LOG, "/attachment/upload", "PUT"),
            needs(Permission.TRACE_SPAN_THREAD_LOG, "/attachment/upload-complete", "POST"),
            needs(Permission.TRACE_SPAN_THREAD_LOG, "/attachment/upload-start", "POST"),
            needs(Permission.TRACE_SPAN_THREAD_LOG, "/guardrails", "POST"),
            needs(Permission.TRACE_SPAN_THREAD_LOG, "/guardrails/validations", "POST"),
            needs(Permission.TRACE_SPAN_THREAD_LOG, "/otel/v1/traces", "POST"),
            needs(Permission.TRACE_DELETE, "/attachment/delete", "POST"),
            needs(Permission.TRACE_DELETE, "/traces/threads/delete", "POST"),
            needs(Permission.PROJECT_CREATE, "/projects/{id}", "PATCH"),
            needs(Permission.PLAYGROUND_USE, "/chat/completions", "POST"),
            needs(Permission.PLAYGROUND_USE, "/local-runners", "GET"),
            needs(Permission.PLAYGROUND_USE, "/local-runners/jobs", "POST"),
            needs(Permission.PLAYGROUND_USE, "/local-runners/jobs/{id}", "GET"),
            needs(Permission.PLAYGROUND_USE, "/local-runners/jobs/{id}/cancel", "POST"),
            needs(Permission.PLAYGROUND_USE, "/local-runners/jobs/{id}/logs", "GET", "POST"),
            needs(Permission.PLAYGROUND_USE, "/local-runners/jobs/{id}/results", "POST"),
            needs(Permission.PLAYGROUND_USE, "/local-runners/{id}", "DELETE", "GET"),
            needs(Permission.PLAYGROUND_USE, "/local-runners/{id}/agents", "PUT"),
            needs(Permission.PLAYGROUND_USE, "/local-runners/{id}/bridge/commands", "POST"),
            needs(Permission.PLAYGROUND_USE, "/local-runners/{id}/bridge/commands/next", "POST"),
            needs(Permission.PLAYGROUND_USE, "/local-runners/{id}/bridge/commands/{id}", "GET"),
            needs(Permission.PLAYGROUND_USE, "/local-runners/{id}/bridge/commands/{id}/results", "POST"),
            needs(Permission.PLAYGROUND_USE, "/local-runners/{id}/checklist", "PATCH"),
            needs(Permission.PLAYGROUND_USE, "/local-runners/{id}/heartbeats", "POST"),
            needs(Permission.PLAYGROUND_USE, "/local-runners/{id}/jobs", "GET"),
            needs(Permission.PLAYGROUND_USE, "/local-runners/{id}/jobs/next", "POST"),
            needs(Permission.PLAYGROUND_USE, "/pairing/sessions", "POST"),
            needs(Permission.PLAYGROUND_USE, "/pairing/sessions/{id}/activate", "POST"),
            needs(Permission.AI_PROVIDER_UPDATE, "/ollama/models", "POST"),
            needs(Permission.AI_PROVIDER_UPDATE, "/ollama/test-connection", "POST"),
            needs(Permission.WORKSPACE_SETTINGS_CONFIGURE, "/environments/delete", "POST"),
            needs(Permission.WORKSPACE_SETTINGS_CONFIGURE, "/feedback-definitions/delete", "POST"),
            needs(Permission.WORKSPACE_SETTINGS_CONFIGURE, "/retention/rules", "GET", "POST"),
            needs(Permission.WORKSPACE_SETTINGS_CONFIGURE, "/retention/rules/{id}", "DELETE", "GET"),
            needs(Permission.EXPERIMENT_CREATE, "/assertion-results", "PUT"),
            needs(Permission.PROMPT_EDIT, "/agent-configs/blueprints", "PATCH", "POST"),
            needs(Permission.PROMPT_EDIT, "/agent-configs/blueprints/environments", "POST"),
            needs(Permission.PROMPT_EDIT, "/agent-configs/blueprints/projects/{id}/masks/{id}", "POST"),
            needs(Permission.PROMPT_EDIT, "/agent-configs/blueprints/remove-keys", "POST"),
            // §3.2 — 66 addresses where membership is enough
            member("/agent-configs/blueprints/environments/{id}/projects/{id}", "DELETE", "GET", "PUT"),
            member("/agent-configs/blueprints/history/projects/{id}", "GET"),
            member("/agent-configs/blueprints/latest/projects/{id}", "GET"),
            member("/agent-configs/blueprints/projects/{id}/names/{id}", "GET"),
            member("/agent-configs/blueprints/{id}", "GET"),
            member("/agent-configs/blueprints/{id}/deltas", "GET"),
            member("/agent-insights/issues", "GET", "POST"),
            member("/agent-insights/issues/{id}", "GET"),
            member("/alerts", "GET"),
            member("/alerts/webhooks/examples", "GET"),
            member("/alerts/{id}", "GET"),
            member("/attachment/download", "GET"),
            member("/attachment/list", "GET"),
            member("/auth", "POST"),
            member("/auth/workspace", "GET"),
            member("/automations/evaluators", "GET"),
            member("/automations/evaluators/traces/{id}/scoring-statuses", "GET"),
            member("/automations/evaluators/{id}", "GET"),
            member("/automations/evaluators/{id}/logs", "GET"),
            member("/environments", "GET", "POST"),
            member("/environments/{id}", "GET", "PATCH"),
            member("/feedback-definitions", "GET", "POST"),
            member("/feedback-definitions/{id}", "DELETE", "GET", "PUT"),
            member("/guardrails/models", "GET"),
            member("/guardrails/models/{id}", "GET"),
            member("/guardrails/models/{id}/runs", "GET"),
            member("/guardrails/models/{id}/runs/{id}", "GET"),
            member("/guardrails/policies", "GET"),
            member("/guardrails/policies/{id}", "GET"),
            member("/llm-provider-key", "GET"),
            member("/llm-provider-key/openrouter/region", "GET"),
            member("/llm-provider-key/{id}", "GET"),
            member("/llm/models", "GET"),
            member("/llm/models/profiles", "GET"),
            member("/ollie/state", "DELETE", "GET", "PUT"),
            member("/projects/{id}/alerts", "GET"),
            member("/projects/{id}/prompts", "GET"),
            member("/report-failures", "GET", "POST"),
            member("/spans", "GET"),
            member("/spans/exists", "GET"),
            member("/spans/feedback-scores/names", "GET"),
            member("/spans/search", "POST"),
            member("/spans/stats", "GET"),
            member("/spans/{id}", "DELETE", "GET"),
            member("/spans/{id}/comments/{id}", "GET"),
            member("/toggles", "GET"),
            member("/traces", "GET"),
            member("/traces/exists", "GET"),
            member("/traces/feedback-scores/names", "GET"),
            member("/traces/search", "POST"),
            member("/traces/stats", "GET"),
            member("/traces/threads", "GET"),
            member("/traces/threads/feedback-scores/names", "GET"),
            member("/traces/threads/retrieve", "POST"),
            member("/traces/threads/search", "POST"),
            member("/traces/threads/stats", "GET"),
            member("/traces/threads/{id}/comments/{id}", "GET"),
            member("/traces/{id}", "GET"),
            member("/traces/{id}/comments/{id}", "GET"),
            member("/welcome-wizard", "GET", "POST"),
            member("/workspace-permissions", "GET"),
            member("/workspaces/configurations", "GET"),
            member("/workspaces/costs", "POST"),
            member("/workspaces/costs/summaries", "POST"),
            member("/workspaces/metrics", "POST"),
            member("/workspaces/metrics/summaries", "POST")));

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
