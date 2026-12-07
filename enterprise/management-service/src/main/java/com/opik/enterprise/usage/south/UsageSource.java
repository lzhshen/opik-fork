package com.opik.enterprise.usage.south;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/**
 * CAP-USAGE: where the spans per workspace per day come from (Opik's side, Q8). The adapter translates the source's
 * workspaces and days into workspace names and dates; days without any span may be left out.
 */
public interface UsageSource {

    /** @throws UsageSourceUnavailableException when the source cannot answer now; nothing is half answered */
    List<WorkspaceDaySpans> spansOn(Collection<LocalDate> days);
}
