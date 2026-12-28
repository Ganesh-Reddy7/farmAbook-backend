-- Equipment of the farmer (rotavator, plough, trailer ...), to follow what each piece earns and costs.
--
-- Adds one table and an optional equipment to returns and expenses. The tractor of both becomes optional, because
-- equipment can be rented out without it; a check keeps at least one of the two. Changes no existing rows.
-- Can be run again. Run before starting a backend that has the TractorEquipment entity (ddl-auto is "validate").
--
-- Undo (first delete or give a tractor to the returns and expenses without one):
--   ALTER TABLE tractor_activity DROP COLUMN equipment_id, ALTER COLUMN tractor_id SET NOT NULL;
--   ALTER TABLE tractor_expense  DROP COLUMN equipment_id, ALTER COLUMN tractor_id SET NOT NULL;
--   DROP TABLE tractor_equipment;
BEGIN;

CREATE TABLE IF NOT EXISTS tractor_equipment (
    id            uuid PRIMARY KEY,
    farmer_id     bigint         NOT NULL REFERENCES farmer (id),
    type          varchar(20)    NOT NULL,
    name          varchar(100),
    purchase_date date,
    purchase_cost numeric(12, 2) CHECK (purchase_cost >= 0),
    is_active     boolean        NOT NULL DEFAULT TRUE,
    created_at    timestamp      NOT NULL DEFAULT now(),
    updated_at    timestamp      NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_tractor_equipment_farmer ON tractor_equipment (farmer_id);

ALTER TABLE tractor_activity
    ADD COLUMN IF NOT EXISTS equipment_id uuid REFERENCES tractor_equipment (id),
    ALTER COLUMN tractor_id DROP NOT NULL,
    DROP CONSTRAINT IF EXISTS tractor_activity_tractor_or_equipment,
    ADD CONSTRAINT tractor_activity_tractor_or_equipment CHECK (tractor_id IS NOT NULL OR equipment_id IS NOT NULL);
CREATE INDEX IF NOT EXISTS idx_tractor_activity_equipment ON tractor_activity (equipment_id);

ALTER TABLE tractor_expense
    ADD COLUMN IF NOT EXISTS equipment_id uuid REFERENCES tractor_equipment (id),
    ALTER COLUMN tractor_id DROP NOT NULL,
    DROP CONSTRAINT IF EXISTS tractor_expense_tractor_or_equipment,
    ADD CONSTRAINT tractor_expense_tractor_or_equipment CHECK (tractor_id IS NOT NULL OR equipment_id IS NOT NULL);
CREATE INDEX IF NOT EXISTS idx_tractor_expense_equipment ON tractor_expense (equipment_id);

COMMIT;
