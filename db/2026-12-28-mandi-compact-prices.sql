-- Mandi: stores a price in less than half the space.
--
-- mandi_prices repeats the commodity, variety and grade in every row and has long ids. Now each combination of
-- the three is one row in mandi_items, and prices point to it and to their market with short numbers.
--
-- Copies all prices to mandi_daily_prices and stops without changing anything if one is missing afterwards.
-- mandi_prices stays as it is, so the backend from before still works. Can be run again, for example when the old
-- backend has saved more prices since; prices that are already there are not touched.
-- Run with the backend stopped, before starting the new one.
--
-- When everything works, free the space of the old table with:
--   DROP TABLE mandi_prices;
-- Undo (only while mandi_prices still exists) with:
--   DROP TABLE mandi_daily_prices, mandi_items;
--   ALTER TABLE mandi_markets DROP COLUMN market_no;
BEGIN;

ALTER TABLE mandi_markets ADD COLUMN IF NOT EXISTS market_no integer GENERATED ALWAYS AS IDENTITY UNIQUE;

-- What a price is for. A few thousand rows.
CREATE TABLE IF NOT EXISTS mandi_items (
    item_no      integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    commodity_id uuid         NOT NULL REFERENCES mandi_commodities (id),
    variety      varchar(150) NOT NULL,
    grade        varchar(100) NOT NULL,
    UNIQUE (commodity_id, variety, grade)
);

-- Rupees per quintal
CREATE TABLE IF NOT EXISTS mandi_daily_prices (
    item_no     integer        NOT NULL REFERENCES mandi_items (item_no),
    market_no   integer        NOT NULL REFERENCES mandi_markets (market_no),
    price_date  date           NOT NULL,
    min_price   numeric(12, 2) NOT NULL CHECK (min_price > 0),
    max_price   numeric(12, 2) NOT NULL CHECK (max_price >= min_price),
    modal_price numeric(12, 2) NOT NULL CHECK (modal_price > 0),   -- what most of the crop was sold for
    -- One price per day, also when the day is imported again. The date is last, so that the days of one item in one
    -- market are next to each other.
    PRIMARY KEY (item_no, market_no, price_date)
);
CREATE INDEX IF NOT EXISTS idx_mandi_daily_prices_date ON mandi_daily_prices (price_date);

INSERT INTO mandi_items (commodity_id, variety, grade)
SELECT DISTINCT p.commodity_id, p.variety, p.grade
FROM mandi_prices p
WHERE NOT EXISTS (SELECT 1 FROM mandi_items i
                  WHERE i.commodity_id = p.commodity_id AND i.variety = p.variety AND i.grade = p.grade);

INSERT INTO mandi_daily_prices (item_no, market_no, price_date, min_price, max_price, modal_price)
SELECT i.item_no, m.market_no, p.price_date, p.min_price, p.max_price, p.modal_price
FROM mandi_prices p
JOIN mandi_items i ON i.commodity_id = p.commodity_id AND i.variety = p.variety AND i.grade = p.grade
JOIN mandi_markets m ON m.id = p.market_id
ORDER BY p.price_date, i.item_no, m.market_no
ON CONFLICT DO NOTHING;

DO $$
DECLARE
    missing bigint;
BEGIN
    SELECT count(*) INTO missing
    FROM mandi_prices p
    LEFT JOIN mandi_items i ON i.commodity_id = p.commodity_id AND i.variety = p.variety AND i.grade = p.grade
    LEFT JOIN mandi_markets m ON m.id = p.market_id
    LEFT JOIN mandi_daily_prices d
           ON d.item_no = i.item_no AND d.market_no = m.market_no AND d.price_date = p.price_date
    WHERE d.item_no IS NULL;
    IF missing > 0 THEN
        RAISE EXCEPTION '% prices were not copied', missing;
    END IF;
END $$;

COMMIT;

ANALYZE mandi_items, mandi_daily_prices;
SELECT (SELECT count(*) FROM mandi_prices) AS old_prices, (SELECT count(*) FROM mandi_daily_prices) AS new_prices,
       pg_size_pretty(pg_total_relation_size('mandi_prices')) AS old_size,
       pg_size_pretty(pg_total_relation_size('mandi_daily_prices') + pg_total_relation_size('mandi_items')) AS new_size;
