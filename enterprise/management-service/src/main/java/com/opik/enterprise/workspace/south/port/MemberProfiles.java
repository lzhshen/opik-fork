package com.opik.enterprise.workspace.south.port;

import java.util.Collection;
import java.util.Map;

/** Asks identity who the members are: their name, department and whether they ever signed in. */
public interface MemberProfiles {

    /** A profile for every given account; name and department are null when nothing is known about someone. */
    Map<String, MemberProfile> of(Collection<String> accounts);

    record MemberProfile(String name, String department, boolean neverSignedIn) {
    }
}
