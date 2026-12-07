-- US-SA-01: service accounts and their keys. A name is unique within its workspace only (Q6); withdrawn and rejected
-- applications are deleted, not kept (rules.md §4).
CREATE TABLE service_account (
    id           CHAR(36)     NOT NULL,
    workspace_id CHAR(36)     NOT NULL,
    name         VARCHAR(128) NOT NULL,
    role_id      VARCHAR(36)  NOT NULL,
    purpose      VARCHAR(512) NOT NULL,
    status       VARCHAR(32)  NOT NULL,
    requested_by VARCHAR(64)  NOT NULL,
    created_at   DATETIME(3)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_service_account_workspace_name (workspace_id, name),
    CONSTRAINT fk_service_account_workspace FOREIGN KEY (workspace_id) REFERENCES workspace (id),
    CONSTRAINT fk_service_account_role FOREIGN KEY (role_id) REFERENCES workspace_role (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Only the secret's SHA-256 digest and its prefix are kept; the secret itself is shown once and never stored.
CREATE TABLE service_account_api_key (
    id                 CHAR(36)    NOT NULL,
    service_account_id CHAR(36)    NOT NULL,
    prefix             VARCHAR(32) NOT NULL,
    secret_hash        CHAR(64)    NOT NULL,
    created_at         DATETIME(3) NOT NULL,
    last_used_at       DATETIME(3) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_service_account_api_key_hash (secret_hash),
    KEY idx_service_account_api_key_account (service_account_id),
    CONSTRAINT fk_service_account_api_key_account FOREIGN KEY (service_account_id) REFERENCES service_account (id)
);
