-- US-USR-03: sessions ended by deactivating their owner are kept, marked, so the browser still holding one can be told
-- "your account is deactivated" rather than "signed out" (AC-3). They never count as live; reactivating drops them.
ALTER TABLE identity_session
    ADD COLUMN ended_by_deactivation BOOLEAN NOT NULL DEFAULT FALSE;
