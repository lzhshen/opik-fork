package com.opik.enterprise.identity.south.port;

public enum SignInFailure {
    /** The identity source said no. */
    REJECTED,
    /** The identity source did not answer in time. */
    TIMED_OUT
}
