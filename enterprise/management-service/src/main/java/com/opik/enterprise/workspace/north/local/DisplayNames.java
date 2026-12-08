package com.opik.enterprise.workspace.north.local;

import com.opik.enterprise.workspace.domain.role.Role;
import com.opik.enterprise.workspace.south.port.MemberProfiles;
import com.opik.enterprise.workspace.south.port.MemberProfiles.MemberProfile;
import com.opik.enterprise.workspace.south.port.RoleRepository;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * The names events carry next to accounts and role ids, so the audit trail can say "陈静（chen.jing）" and
 * "标注 → 只读" without reaching back into identity or workspace (design §3.1.4, rule 4). A person nobody knows the
 * name of goes by the account; the directory being down never fails the operation.
 */
@Component
public class DisplayNames {

    private final MemberProfiles profiles;
    private final RoleRepository roles;

    DisplayNames(MemberProfiles profiles, RoleRepository roles) {
        this.profiles = profiles;
        this.roles = roles;
    }

    /** The person's name, or the account when nobody knows it. */
    public String ofPerson(String account) {
        return ofPeople(List.of(account)).get(account);
    }

    /** Every given account's name, in the order given. */
    Map<String, String> ofPeople(Collection<String> accounts) {
        Map<String, MemberProfile> known = accounts.isEmpty() ? Map.of() : profiles.of(accounts);
        Map<String, String> names = new LinkedHashMap<>();
        accounts.forEach(account -> names.put(account, Optional.ofNullable(known.get(account))
                .map(MemberProfile::name).filter(name -> !name.isBlank()).orElse(account)));
        return names;
    }

    /** The role's name (Manage, Write, Annotate, Read or the custom role's own); null for no role. */
    String ofRole(String roleId) {
        return roleId == null ? null : roles.findById(roleId).map(Role::name).orElse(roleId);
    }
}
