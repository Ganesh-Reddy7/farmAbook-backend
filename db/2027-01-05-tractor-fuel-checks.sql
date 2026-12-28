-- What the farmer found in the tank of a tractor, or used or lost beyond the estimate.
--
-- Adds only the table tractor_fuel_checks. Changes no existing values. Can be run again.
-- Run before starting a backend that has TractorFuelCheck (ddl-auto is "validate").
--
-- Undo (loses these entries): DROP TABLE tractor_fuel_checks;
BEGIN;

CREATE TABLE IF NOT EXISTS tractor_fuel_checks (
    id               uuid PRIMARY KEY,
    tractor_id       bigint NOT NULL REFERENCES tractor (id) ON DELETE CASCADE,
    kind             varchar(10) NOT NULL CHECK (kind IN ('LEFT', 'EXTRA', 'LOST')),
    litres           numeric(8, 2) NOT NULL CHECK (litres >= 0),  -- as entered: left in the tank, or used or lost
    litres_left      numeric(8, 2) NOT NULL CHECK (litres_left >= 0),
    difference       numeric(8, 2),                               -- to the estimate; empty when there was none
    last_expense_id  bigint NOT NULL,                             -- later entries came after this check
    last_activity_id bigint NOT NULL,
    created_at       timestamp(6) NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_tractor_fuel_checks_tractor ON tractor_fuel_checks (tractor_id, created_at);

COMMIT;
