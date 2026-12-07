package com.opik.enterprise.usage.pl;

/** One workspace's spans in the last 30 days; {@code spans} is null when usage is not available. */
public record OneWorkspaceUsage(boolean available, String workspace, Long spans) {
}
