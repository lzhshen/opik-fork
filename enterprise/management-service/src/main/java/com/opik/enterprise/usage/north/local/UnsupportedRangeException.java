package com.opik.enterprise.usage.north.local;

/** The trend only offers the last 7, 30 or 90 days. */
public class UnsupportedRangeException extends RuntimeException {

    public UnsupportedRangeException(int days) {
        super("The trend covers the last 7, 30 or 90 days, not " + days);
    }
}
