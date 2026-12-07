package com.opik.enterprise.workspace.domain.serviceaccount;

/** A service account rule (rules.md §4) refused what was asked; nothing was changed. */
public class ServiceAccountRuleViolation extends RuntimeException {

    public enum Rule {
        NAME_REQUIRED, PURPOSE_REQUIRED, ROLE_NOT_ALLOWED, WORKSPACE_ARCHIVED, NOT_PENDING, NOT_ACTIVE
    }

    private final Rule rule;

    public ServiceAccountRuleViolation(Rule rule) {
        super("Service account rule broken: " + rule);
        this.rule = rule;
    }

    public Rule rule() {
        return rule;
    }
}
