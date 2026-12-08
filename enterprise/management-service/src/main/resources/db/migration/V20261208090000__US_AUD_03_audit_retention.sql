-- US-AUD-03: how long audit records are kept (rules.md §7). One row at most (id 1); without it records are kept the
-- default 180 days. Only the platform admin's settings page changes it, and each change is itself an audit record.
CREATE TABLE audit_setting (
    id             TINYINT  NOT NULL,
    retention_days INT      NOT NULL,
    PRIMARY KEY (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
