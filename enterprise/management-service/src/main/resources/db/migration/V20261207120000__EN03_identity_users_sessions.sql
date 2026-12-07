-- EN-03: the minimal identity model the access decision needs: users (with their platform role) and their sessions.
CREATE TABLE identity_user (
    account       VARCHAR(64)  NOT NULL,
    display_name  VARCHAR(128) NULL,
    department    VARCHAR(128) NULL,
    platform_role VARCHAR(32)  NOT NULL,
    status        VARCHAR(16)  NOT NULL,
    created_at    DATETIME(3)  NOT NULL,
    PRIMARY KEY (account)
);

-- id is the SHA-256 digest of the browser's sessionToken; the token itself is never stored.
CREATE TABLE identity_session (
    id         CHAR(64)    NOT NULL,
    account    VARCHAR(64) NOT NULL,
    expires_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_identity_session_account (account),
    CONSTRAINT fk_identity_session_user FOREIGN KEY (account) REFERENCES identity_user (account)
);
