package com.opik.enterprise.identity.south.adapter;

import com.opik.enterprise.identity.south.port.DirectoryUnavailableException;
import com.opik.enterprise.identity.south.port.EmployeeDirectoryPort;
import com.opik.enterprise.identity.south.port.EmployeeProfile;
import java.util.Collection;
import java.util.List;
import org.springframework.dao.DataAccessException;

/** The local directory table (Q2): seeded from a file at startup and joined by everyone who signs in. */
class LocalEmployeeDirectoryAdapter implements EmployeeDirectoryPort {

    private static final int MAX_RESULTS = 50;

    private final DirectoryMapper mapper;

    LocalEmployeeDirectoryAdapter(DirectoryMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<EmployeeProfile> search(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }
        try {
            return mapper.search("%" + escapeLike(keyword.strip()) + "%", MAX_RESULTS);
        } catch (DataAccessException e) {
            throw new DirectoryUnavailableException("The local employee directory cannot be read", e);
        }
    }

    @Override
    public List<EmployeeProfile> findByAccounts(Collection<String> accounts) {
        if (accounts.isEmpty()) {
            return List.of();
        }
        try {
            return mapper.findByAccounts(accounts);
        } catch (DataAccessException e) {
            throw new DirectoryUnavailableException("The local employee directory cannot be read", e);
        }
    }

    @Override
    public void enlist(EmployeeProfile employee) {
        mapper.upsert(employee);
    }

    private static String escapeLike(String keyword) {
        return keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
