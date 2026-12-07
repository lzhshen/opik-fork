package com.opik.enterprise.usage.south;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/** Until a real source is verified (Q8): usage is never available. */
class UnavailableUsageSource implements UsageSource {

    @Override
    public List<WorkspaceDaySpans> spansOn(Collection<LocalDate> days) {
        throw new UsageSourceUnavailableException("No usage source is configured (enterprise.usage.source)");
    }
}
