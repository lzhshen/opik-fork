package com.opik.enterprise.identity.south.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.opik.enterprise.MySqlTestcontainer;
import com.opik.enterprise.identity.south.port.DirectoryUnavailableException;
import com.opik.enterprise.identity.south.port.EmployeeDirectoryPort;
import com.opik.enterprise.identity.south.port.EmployeeProfile;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * CAP-DIR looked up by account (US-MEM-01): the members' names and departments, including people who never signed in.
 * The local directory runs on the real MySQL table seeded from the sample file; the stub in memory.
 */
@SpringBootTest(properties = "enterprise.identity.directory=local")
@Import(MySqlTestcontainer.class)
class EmployeeDirectoryLookupTest {

    @Autowired
    EmployeeDirectoryPort localDirectory;

    @Test
    void localDirectoryFindsPeopleWhoNeverSignedInAndSeveralAtOnce() {
        assertThat(localDirectory).isInstanceOf(LocalEmployeeDirectoryAdapter.class);

        assertThat(localDirectory.findByAccounts(List.of("xu.li", "liu.yang", "nobody.here")))
                .containsExactlyInAnyOrder(
                        new EmployeeProfile("xu.li", "徐丽", "数据科学部"),
                        new EmployeeProfile("liu.yang", "刘洋", "产品部"));
    }

    @Test
    void localDirectoryAnswersNothingForNoAccounts() {
        assertThat(localDirectory.findByAccounts(List.of())).isEmpty();
    }

    @Test
    void stubDirectoryAnswersTheSamplePeopleAndReportsUnavailableInsteadOfNobody() {
        StubEmployeeDirectoryAdapter stub = new StubEmployeeDirectoryAdapter();

        assertThat(stub.findByAccounts(List.of("xu.li", "nobody.here")))
                .containsExactly(new EmployeeProfile("xu.li", "徐丽", "数据科学部"));

        stub.makeUnavailable(true);
        assertThatThrownBy(() -> stub.findByAccounts(List.of("xu.li")))
                .isInstanceOf(DirectoryUnavailableException.class);
    }
}
