-- Rent & Buy connected with the Tractor module and the crop costs: farmers offer their own tractors and equipment,
-- add the earned rent to the returns and a paid rent to a crop.
--
-- Adds one table and one empty column each to tractor_activity and investment, and changes no rows. Can be run again.
-- Needs 2027-01-18-rent-and-buy.sql. Run before starting a backend whose TractorActivity has a dealId (ddl-auto is
-- "validate"); an older backend goes on working with it.
--
-- Undo:
--   ALTER TABLE investment DROP COLUMN deal_id;
--   ALTER TABLE tractor_activity DROP COLUMN deal_id;
--   DROP TABLE tractor_offers;
BEGIN;

-- Which tractor or equipment an item of Rent & Buy is. One machine can have several over time.
CREATE TABLE IF NOT EXISTS tractor_offers (
    item_id      uuid PRIMARY KEY REFERENCES exchange_items (id) ON DELETE CASCADE,
    tractor_id   bigint REFERENCES tractor (id) ON DELETE CASCADE,
    equipment_id uuid REFERENCES tractor_equipment (id) ON DELETE CASCADE,
    CONSTRAINT tractor_offers_one_machine CHECK ((tractor_id IS NULL) <> (equipment_id IS NULL))
);
CREATE INDEX IF NOT EXISTS idx_tractor_offers_tractor ON tractor_offers (tractor_id);
CREATE INDEX IF NOT EXISTS idx_tractor_offers_equipment ON tractor_offers (equipment_id);

-- The rent a return comes from, which counts once
ALTER TABLE tractor_activity
    ADD COLUMN IF NOT EXISTS deal_id uuid UNIQUE REFERENCES exchange_deals (id) ON DELETE SET NULL;

-- The rent an investment is the cost of, once per crop. A removed investment does not count.
ALTER TABLE investment
    ADD COLUMN IF NOT EXISTS deal_id uuid REFERENCES exchange_deals (id) ON DELETE SET NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_investment_deal_crop ON investment (deal_id, cycle_id) WHERE is_active;

COMMIT;
