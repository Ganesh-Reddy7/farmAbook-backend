-- Forgot password: one-time codes, and ending logins after a reset.
-- Adds one table and one column that starts empty. Changes no existing data.
BEGIN;

ALTER TABLE users ADD COLUMN password_changed_at timestamptz;

-- The newest code of a user. The code itself is never stored, only its hash.
CREATE TABLE password_resets (
    user_id    uuid PRIMARY KEY REFERENCES users (user_id) ON DELETE CASCADE,
    code_hash  varchar(100),
    expires_at timestamptz NOT NULL,
    attempts   integer     NOT NULL DEFAULT 0,
    by_admin   boolean     NOT NULL DEFAULT false,
    sent_at    timestamptz,
    day_start  timestamptz,
    day_count  integer     NOT NULL DEFAULT 0
);

COMMIT;
