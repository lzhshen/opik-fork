package com.opik.enterprise.identity.south.adapter;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.opik.enterprise.identity.south.port.DirectoryUnavailableException;
import com.opik.enterprise.identity.south.port.EmployeeProfile;
import java.util.Collection;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

/** EN-02 AC-6 (adapter contract): a directory table that cannot be read is reported as unavailable. */
class LocalEmployeeDirectoryAdapterTest {

    @Test
    void anUnreachableDirectoryTableIsReportedAsUnavailable() {
        DirectoryMapper unreachable = new DirectoryMapper() {
            @Override
            public List<EmployeeProfile> search(String pattern, int limit) {
                throw new DataAccessResourceFailureException("connection refused");
            }

            @Override
            public List<EmployeeProfile> findByAccounts(Collection<String> accounts) {
                throw new DataAccessResourceFailureException("connection refused");
            }

            @Override
            public void upsert(EmployeeProfile employee) {
            }
        };

        assertThatThrownBy(() -> new LocalEmployeeDirectoryAdapter(unreachable).search("gao"))
                .isInstanceOf(DirectoryUnavailableException.class);
        assertThatThrownBy(() -> new LocalEmployeeDirectoryAdapter(unreachable).findByAccounts(List.of("gao.peng")))
                .isInstanceOf(DirectoryUnavailableException.class);
    }
}
