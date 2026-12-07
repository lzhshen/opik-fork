-- US-ADM-01: when each person last signed in, for the admin console overview's "active in the last 7 days".
-- Signing out keeps it; people enrolled before this start without one.
ALTER TABLE identity_user
    ADD COLUMN last_login_at DATETIME(3) NULL;
