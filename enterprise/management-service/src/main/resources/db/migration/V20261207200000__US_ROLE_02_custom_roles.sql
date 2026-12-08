-- US-ROLE-02: custom roles. A custom role starts from Write, Annotate or Read (base_role_id) and keeps only the names
-- it adds to or removes from that base role; its permissions are computed from them, so the built-in definitions stay
-- the single source of the base names.
ALTER TABLE workspace_role
    ADD COLUMN base_role_id VARCHAR(36)  NULL,
    ADD COLUMN description  VARCHAR(500) NOT NULL DEFAULT '',
    ADD COLUMN created_at   DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    ADD CONSTRAINT fk_workspace_role_base FOREIGN KEY (base_role_id) REFERENCES workspace_role (id);

CREATE TABLE workspace_role_adjustment (
    role_id    VARCHAR(36) NOT NULL,
    permission VARCHAR(64) NOT NULL,
    adjustment VARCHAR(8)  NOT NULL, -- ADDED or REMOVED
    PRIMARY KEY (role_id, permission),
    CONSTRAINT fk_workspace_role_adjustment_role FOREIGN KEY (role_id) REFERENCES workspace_role (id)
        ON DELETE CASCADE
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
