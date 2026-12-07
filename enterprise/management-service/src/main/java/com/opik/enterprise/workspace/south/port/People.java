package com.opik.enterprise.workspace.south.port;

import java.util.Collection;
import java.util.List;

/** Asks identity who some accounts are: whether they are employees and platform admins, and their names. */
public interface People {

    /**
     * One answer per distinct account, in the order asked.
     *
     * @throws PeopleUnavailableException when the employee directory cannot be reached
     */
    List<Person> lookup(Collection<String> accounts);
}
