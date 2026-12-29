-- Logins now last 30 days, so signing out has to end them on the server too.
--
-- Adds only the table ended_logins. Changes no existing values. Can be run again.
-- Run before starting a backend that has EndedLogin (ddl-auto is "validate").
--
-- Undo (logins that were signed out could be used again until they expire): DROP TABLE ended_logins;
BEGIN;

CREATE TABLE IF NOT EXISTS ended_logins (
    login_id   uuid PRIMARY KEY,         -- the id inside the login, not of a user
    expires_at timestamptz NOT NULL      -- from then on the login is over anyway and the row is deleted
);

CREATE INDEX IF NOT EXISTS idx_ended_logins_expires_at ON ended_logins (expires_at);

COMMIT;
