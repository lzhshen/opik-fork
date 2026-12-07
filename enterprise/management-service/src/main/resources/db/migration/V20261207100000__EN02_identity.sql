-- EN-02 identity: enrolled users, their sessions, and the local employee directory (Q2).

CREATE TABLE identity_user (
    account       VARCHAR(128) NOT NULL PRIMARY KEY,
    name          VARCHAR(128) NOT NULL,
    department    VARCHAR(255) NOT NULL,
    platform_role VARCHAR(32)  NOT NULL,
    status        VARCHAR(32)  NOT NULL,
    built_in      BOOLEAN      NOT NULL DEFAULT FALSE,
    enrolled_at   TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- session_id is the SHA-256 of the sessionToken cookie; the token itself is never stored.
CREATE TABLE identity_session (
    session_id CHAR(64)     NOT NULL PRIMARY KEY,
    account    VARCHAR(128) NOT NULL,
    expires_at BIGINT       NOT NULL COMMENT 'epoch milliseconds',
    INDEX idx_identity_session_account (account),
    CONSTRAINT fk_identity_session_user FOREIGN KEY (account) REFERENCES identity_user (account) ON DELETE CASCADE
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Local employee directory for dev/test: seeded from a file and joined by everyone who signs in.
CREATE TABLE identity_directory_employee (
    account    VARCHAR(128) NOT NULL PRIMARY KEY,
    name       VARCHAR(128) NOT NULL,
    department VARCHAR(255) NOT NULL
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
