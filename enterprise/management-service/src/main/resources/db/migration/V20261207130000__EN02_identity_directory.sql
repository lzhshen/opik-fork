-- EN-02 identity: built-in admin marker on users and the local employee directory (Q2, Q5).

ALTER TABLE identity_user
    MODIFY COLUMN department VARCHAR(255) NULL,
    MODIFY COLUMN status     VARCHAR(32)  NOT NULL,
    ADD COLUMN built_in      BOOLEAN      NOT NULL DEFAULT FALSE AFTER status;

-- Local employee directory for dev/test: seeded from a file and joined by everyone who signs in.
CREATE TABLE identity_directory_employee (
    account    VARCHAR(128) NOT NULL PRIMARY KEY,
    name       VARCHAR(128) NOT NULL,
    department VARCHAR(255) NOT NULL
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
