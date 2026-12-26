-- E-Market: keeps every finished inspection, with who did it, for the "Inspected" list of quality inspectors.
-- Until now a result was only on the listing, and was removed when the farmer changed the quality of the crop.
--
-- Adds one table and copies the results that listings have now. Nobody saved who did those, so only admins see them.
-- Changes nothing that exists. Can be run again. Undo with: DROP TABLE market_inspections;
-- Run before starting a backend that has the MarketInspection entity.
BEGIN;

CREATE TABLE IF NOT EXISTS market_inspections (
    id             uuid PRIMARY KEY,
    listing_id     uuid           NOT NULL REFERENCES market_listings (id) ON DELETE CASCADE,
    inspector_id   uuid REFERENCES users (user_id),   -- null for results from before this table
    inspector_name varchar(255),
    passed         boolean        NOT NULL,
    note           varchar(500)   NOT NULL,
    -- What was looked at. The farmer can change the listing later.
    variety        varchar(100),
    grade          varchar(5)     NOT NULL,
    quantity       numeric(12, 2) NOT NULL,
    file_id        uuid REFERENCES market_listing_files (id) ON DELETE SET NULL,
    inspected_at   timestamp(6)   NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_market_inspections_inspector ON market_inspections (inspector_id, inspected_at DESC);
CREATE INDEX IF NOT EXISTS idx_market_inspections_date ON market_inspections (inspected_at DESC);
CREATE INDEX IF NOT EXISTS idx_market_inspections_listing ON market_inspections (listing_id);

INSERT INTO market_inspections (id, listing_id, passed, note, variety, grade, quantity, file_id, inspected_at)
SELECT gen_random_uuid(), l.id, l.inspection_status = 'PASSED', coalesce(l.inspection_note, ''), l.variety, l.grade,
       l.quantity,
       (SELECT f.id FROM market_listing_files f WHERE f.listing_id = l.id AND f.kind = 'INSPECTION_REPORT'
        ORDER BY f.created_at DESC LIMIT 1),
       l.inspected_at
FROM market_listings l
WHERE l.inspection_status IN ('PASSED', 'FAILED') AND l.inspected_at IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM market_inspections i WHERE i.listing_id = l.id);

COMMIT;
