-- Optional equipment on planned tractor jobs, so it can be carried over to the return when the job is finished.
--
-- Adds one empty column to tractor_schedule. Changes no existing rows. Can be run again.
-- Needs 2027-01-01-tractor-equipment.sql. Run before starting a backend whose TractorSchedule has equipment
-- (ddl-auto is "validate").
--
-- Undo: ALTER TABLE tractor_schedule DROP COLUMN equipment_id;
BEGIN;

ALTER TABLE tractor_schedule
    ADD COLUMN IF NOT EXISTS equipment_id uuid REFERENCES tractor_equipment (id);
CREATE INDEX IF NOT EXISTS idx_tractor_schedule_equipment ON tractor_schedule (equipment_id);

COMMIT;
