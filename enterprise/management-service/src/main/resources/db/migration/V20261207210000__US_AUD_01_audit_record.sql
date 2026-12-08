-- US-AUD-01: the audit trail (rules.md §7). Append only: nothing in the service updates or deletes a row by hand;
-- the sequence number is the record id shown as AUD-<seq>. Category and action are codes; their Chinese and English
-- names live in the audit module (AuditCategory, AuditAction). Never holds an API key's secret or a session token.
CREATE TABLE audit_record (
    seq            BIGINT        NOT NULL AUTO_INCREMENT,
    occurred_at    DATETIME(3)   NOT NULL,
    actor_account  VARCHAR(128)  NULL,
    actor_name     VARCHAR(128)  NOT NULL,
    category       VARCHAR(32)   NOT NULL,
    action         VARCHAR(64)   NOT NULL,
    target         VARCHAR(255)  NULL,
    workspace_name VARCHAR(128)  NULL,
    detail         VARCHAR(1024) NULL,
    source_ip      VARCHAR(64)   NULL,
    succeeded      BOOLEAN       NOT NULL,
    PRIMARY KEY (seq),
    KEY idx_audit_record_occurred_at (occurred_at)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
