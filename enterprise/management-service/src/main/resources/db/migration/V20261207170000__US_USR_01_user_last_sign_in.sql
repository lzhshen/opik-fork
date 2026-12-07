-- US-USR-01: when each user last signed in, shown in the admin console's user list. Unknown for earlier sign-ins.
ALTER TABLE identity_user
    ADD COLUMN last_sign_in_at DATETIME(3) NULL;
