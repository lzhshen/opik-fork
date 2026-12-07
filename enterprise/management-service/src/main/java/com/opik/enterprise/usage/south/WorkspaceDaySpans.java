package com.opik.enterprise.usage.south;

import java.time.LocalDate;

/** How many spans one workspace (by name) received on one day. */
public record WorkspaceDaySpans(String workspace, LocalDate date, long spans) {
}
