package com.opik.enterprise.usage.pl;

import java.util.List;

/** Every workspace's spans in the last 30 days, highest first, with its share of the platform's in percent. */
public record WorkspaceUsage(boolean available, List<Row> workspaces) {

    public static WorkspaceUsage unavailable() {
        return new WorkspaceUsage(false, List.of());
    }

    public record Row(String workspace, long spans, double sharePercent) {
    }
}
