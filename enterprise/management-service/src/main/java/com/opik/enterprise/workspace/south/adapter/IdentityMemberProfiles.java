package com.opik.enterprise.workspace.south.adapter;

import com.opik.enterprise.identity.north.local.IdentityAppService;
import com.opik.enterprise.identity.pl.EmployeeRecord;
import com.opik.enterprise.workspace.south.port.MemberProfiles;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
class IdentityMemberProfiles implements MemberProfiles {

    private final IdentityAppService identity;

    IdentityMemberProfiles(IdentityAppService identity) {
        this.identity = identity;
    }

    @Override
    public Map<String, MemberProfile> of(Collection<String> accounts) {
        return identity.lookUpEmployees(accounts).stream().collect(Collectors.toMap(EmployeeRecord::account,
                record -> new MemberProfile(record.name(), record.department(), !record.everSignedIn()),
                (first, second) -> first));
    }
}
