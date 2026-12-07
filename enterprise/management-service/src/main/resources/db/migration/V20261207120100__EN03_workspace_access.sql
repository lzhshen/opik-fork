-- EN-03: workspaces, the built-in roles and memberships the access decision reads.
CREATE TABLE workspace_role (
    id   VARCHAR(36) NOT NULL,
    name VARCHAR(64) NOT NULL,
    kind VARCHAR(16) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_workspace_role_name (name)
);

INSERT INTO workspace_role (id, name, kind) VALUES
    ('manage', 'Manage', 'BUILT_IN'),
    ('write', 'Write', 'BUILT_IN'),
    ('annotate', 'Annotate', 'BUILT_IN'),
    ('read', 'Read', 'BUILT_IN');

CREATE TABLE workspace (
    id         CHAR(36)    NOT NULL,
    name       VARCHAR(64) NOT NULL,
    status     VARCHAR(16) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_workspace_name (name)
);

-- account refers to identity's user by value only: contexts do not share foreign keys.
CREATE TABLE workspace_member (
    workspace_id CHAR(36)    NOT NULL,
    account      VARCHAR(64) NOT NULL,
    role_id      VARCHAR(36) NOT NULL,
    PRIMARY KEY (workspace_id, account),
    KEY idx_workspace_member_account (account),
    CONSTRAINT fk_workspace_member_workspace FOREIGN KEY (workspace_id) REFERENCES workspace (id),
    CONSTRAINT fk_workspace_member_role FOREIGN KEY (role_id) REFERENCES workspace_role (id)
);
