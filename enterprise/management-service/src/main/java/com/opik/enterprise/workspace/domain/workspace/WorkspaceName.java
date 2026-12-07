package com.opik.enterprise.workspace.domain.workspace;

import java.util.regex.Pattern;

/**
 * A workspace name (rule 2): at least 3 characters, only lowercase letters, numbers and dashes, starting with a letter
 * or number. It appears in addresses and SDK configuration, is unique across the platform (archived workspaces
 * included) and is never renamed.
 */
public record WorkspaceName(String value) {

    private static final Pattern RULE = Pattern.compile("^[a-z0-9][a-z0-9-]{2,}$");

    public WorkspaceName {
        if (value == null || !RULE.matcher(value).matches()) {
            throw new InvalidWorkspaceNameException(value);
        }
    }

    public static WorkspaceName of(String value) {
        return new WorkspaceName(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
