-- Lets a running tractor job be paused and resumed, and counts only the time worked.
--
-- tractor_schedule: allows the status PAUSED and adds
--   clock_started_at  when the clock last started; empty unless the job is running
--   worked_seconds    time worked before that, 0 for all existing jobs
-- Changes no existing values. A job that is running now keeps its time, counted from updated_at as before.
-- Can be run again. Run before starting a backend whose TractorSchedule has these fields (ddl-auto is "validate").
--
-- Undo (only without paused jobs):
--   ALTER TABLE tractor_schedule DROP COLUMN clock_started_at, DROP COLUMN worked_seconds;
--   and add tractor_schedule_status_check again without 'PAUSED'.
BEGIN;

ALTER TABLE tractor_schedule
    ADD COLUMN IF NOT EXISTS clock_started_at timestamp(6),
    ADD COLUMN IF NOT EXISTS worked_seconds bigint NOT NULL DEFAULT 0;

ALTER TABLE tractor_schedule DROP CONSTRAINT IF EXISTS tractor_schedule_status_check;
ALTER TABLE tractor_schedule ADD CONSTRAINT tractor_schedule_status_check
    CHECK (status IN ('PENDING', 'IN_PROGRESS', 'PAUSED', 'COMPLETED', 'CANCELLED'));

COMMIT;
