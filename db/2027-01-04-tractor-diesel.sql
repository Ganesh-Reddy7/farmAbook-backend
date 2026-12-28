-- Diesel used per tractor job, and the diesel price of each district.
--
-- tractor_activity: adds
--   fuel_litres  diesel the job used, as noted by the farmer; empty for all existing returns
--   fuel_cost    what that diesel cost at the price of the day it was noted
--   Both are for information. Expenses still count diesel only when it is bought.
-- diesel_prices: the latest price per state (district_id is empty) and per district, filled by the backend every day.
-- Changes no existing values. Can be run again.
-- Run before starting a backend whose TractorActivity has these fields (ddl-auto is "validate").
--
-- Undo (loses the noted diesel):
--   ALTER TABLE tractor_activity DROP COLUMN fuel_litres, DROP COLUMN fuel_cost;
--   DROP TABLE diesel_prices;
BEGIN;

ALTER TABLE tractor_activity
    ADD COLUMN IF NOT EXISTS fuel_litres numeric(8, 2) CHECK (fuel_litres > 0),
    ADD COLUMN IF NOT EXISTS fuel_cost numeric(12, 2);

CREATE TABLE IF NOT EXISTS diesel_prices (
    state_id    uuid NOT NULL REFERENCES states (id),
    district_id uuid REFERENCES districts (id),
    price       numeric(6, 2) NOT NULL CHECK (price > 0),
    price_date  date NOT NULL,
    UNIQUE NULLS NOT DISTINCT (state_id, district_id)
);

COMMIT;
