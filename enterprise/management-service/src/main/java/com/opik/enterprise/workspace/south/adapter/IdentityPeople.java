package com.opik.enterprise.workspace.south.adapter;

import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.pl.EmployeeDirectoryUnavailableException;
import com.opik.enterprise.workspace.south.port.People;
import com.opik.enterprise.workspace.south.port.PeopleUnavailableException;
import com.opik.enterprise.workspace.south.port.Person;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class IdentityPeople implements People {

    private final IdentityAppService identity;

    IdentityPeople(IdentityAppService identity) {
        this.identity = identity;
    }

    @Override
    public List<Person> lookup(Collection<String> accounts) {
        try {
            return identity.lookupEmployees(accounts).stream()
                    .map(known -> new Person(known.account(), known.employee(), known.platformAdmin(), known.name()))
                    .toList();
        } catch (EmployeeDirectoryUnavailableException e) {
            throw new PeopleUnavailableException(e);
        }
    }
}
