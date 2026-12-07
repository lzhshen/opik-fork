package com.opik.enterprise.usage.south;

/** CAP-USAGE cannot answer now; the days asked for are asked again on the next collection. */
public class UsageSourceUnavailableException extends RuntimeException {

    public UsageSourceUnavailableException(String message) {
        super(message);
    }
}
