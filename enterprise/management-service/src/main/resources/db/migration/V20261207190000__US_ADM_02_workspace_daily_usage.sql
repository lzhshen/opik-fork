-- US-ADM-02: spans per workspace per day, collected once a day from CAP-USAGE (design §3.5).
-- The workspace is kept by name: usage depends on no other module, and names are never reused (Q7).
CREATE TABLE workspace_daily_usage (
    workspace_name VARCHAR(100) NOT NULL,
    usage_date     DATE         NOT NULL,
    span_count     BIGINT       NOT NULL,
    PRIMARY KEY (usage_date, workspace_name)
);
