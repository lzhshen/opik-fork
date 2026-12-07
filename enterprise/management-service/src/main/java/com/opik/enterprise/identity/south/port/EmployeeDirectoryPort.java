package com.opik.enterprise.identity.south.port;

import java.util.Collection;
import java.util.List;

/**
 * The employee directory (CAP-DIR): everyone who can be added to a workspace, signed in before or not.
 * When the directory cannot be reached it throws {@link DirectoryUnavailableException}; it never answers an empty
 * list in place of "unavailable".
 */
public interface EmployeeDirectoryPort {

    /** Employees whose name, account or department contains the keyword. */
    List<EmployeeProfile> search(String keyword);

    /** The employees with these accounts, signed in before or not; accounts the directory does not know are left out. */
    List<EmployeeProfile> findByAccounts(Collection<String> accounts);

    /** Records someone the identity source has just vouched for, so they can be found afterwards (Q2). */
    void enlist(EmployeeProfile employee);
}
