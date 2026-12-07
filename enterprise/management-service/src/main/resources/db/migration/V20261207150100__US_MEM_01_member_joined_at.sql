-- US-MEM-01: when each person joined the workspace, shown in the member list. Existing rows start from now.
ALTER TABLE workspace_member
    ADD COLUMN joined_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3);
