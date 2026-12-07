package com.opik.enterprise.identity.south.adapter;

import com.opik.enterprise.identity.south.port.DirectoryUnavailableException;
import com.opik.enterprise.identity.south.port.EmployeeDirectoryPort;
import com.opik.enterprise.identity.south.port.EmployeeProfile;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentSkipListMap;

/** Employee-directory test double (fixtures.md, 替身样例): the sample people in memory; can be made unavailable. */
public class StubEmployeeDirectoryAdapter implements EmployeeDirectoryPort {

    private final Map<String, EmployeeProfile> employees = new ConcurrentSkipListMap<>();
    private volatile boolean unavailable;

    StubEmployeeDirectoryAdapter() {
        SamplePeople.ALL.forEach(this::enlist);
    }

    @Override
    public List<EmployeeProfile> search(String keyword) {
        if (unavailable) {
            throw new DirectoryUnavailableException("The stub employee directory is arranged to be unavailable", null);
        }
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }
        String needle = keyword.strip().toLowerCase(Locale.ROOT);
        return employees.values().stream()
                .filter(employee -> contains(employee.name(), needle) || contains(employee.account(), needle)
                        || contains(employee.department(), needle))
                .toList();
    }

    @Override
    public List<EmployeeProfile> findByAccounts(Collection<String> accounts) {
        if (unavailable) {
            throw new DirectoryUnavailableException("The stub employee directory is arranged to be unavailable", null);
        }
        return accounts.stream().map(employees::get).filter(java.util.Objects::nonNull).toList();
    }

    @Override
    public void enlist(EmployeeProfile employee) {
        employees.put(employee.account(), employee);
    }

    /** Arranges the directory to be unreachable (or back to normal). */
    public void makeUnavailable(boolean unavailable) {
        this.unavailable = unavailable;
    }

    private static boolean contains(String field, String needle) {
        return field.toLowerCase(Locale.ROOT).contains(needle);
    }
}
