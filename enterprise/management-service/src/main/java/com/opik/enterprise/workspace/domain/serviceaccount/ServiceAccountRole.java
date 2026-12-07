package com.opik.enterprise.workspace.domain.serviceaccount;

import java.util.Arrays;

/** The only two roles a service account may hold (rules.md §4): never Manage, Annotate or a custom role. */
public enum ServiceAccountRole {
    READ("read", "Read"), WRITE("write", "Write");

    private final String roleId;
    private final String roleName;

    ServiceAccountRole(String roleId, String roleName) {
        this.roleId = roleId;
        this.roleName = roleName;
    }

    /**
     * The role asked for, by its id or English name; Read when none is given (the default).
     *
     * @throws ServiceAccountRuleViolation for any other role
     */
    public static ServiceAccountRole of(String role) {
        if (role == null || role.isBlank()) {
            return READ;
        }
        return Arrays.stream(values())
                .filter(candidate -> candidate.roleId.equals(role) || candidate.roleName.equals(role))
                .findFirst()
                .orElseThrow(() -> new ServiceAccountRuleViolation(ServiceAccountRuleViolation.Rule.ROLE_NOT_ALLOWED));
    }

    public String roleId() {
        return roleId;
    }

    public String roleName() {
        return roleName;
    }
}
