-- US-WS-04: when a workspace was archived, shown on its detail page; null while it is in use.
ALTER TABLE workspace
    ADD COLUMN archived_at DATETIME(3) NULL;
