-- US-AUD-01: digests of deleted service account keys, so a call with one is told apart from a made-up key and
-- recorded under the service account it belonged to (rules.md §7, "API Key 请求被拒绝"). Only the digest is kept.
CREATE TABLE revoked_api_key (
    secret_hash          CHAR(64)     NOT NULL,
    service_account_name VARCHAR(128) NOT NULL,
    revoked_at           DATETIME(3)  NOT NULL,
    PRIMARY KEY (secret_hash)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
