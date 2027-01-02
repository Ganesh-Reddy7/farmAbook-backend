-- Livestock: buyer and seller rate each other, and a bought animal can be added to the investments.
--
-- Adds one table and one empty column. Needs 2027-01-25-livestock.sql. Run once, before starting a backend whose
-- Investment has a livestockRequestId (ddl-auto is "validate"); an older backend goes on working with it.
--
-- Undo, which deletes the ratings; investments stay, but no longer know which animal they are for:
--   ALTER TABLE investment DROP COLUMN livestock_request_id;
--   DROP TABLE livestock_ratings;
BEGIN;

-- Both sides can rate each other once per sold request
CREATE TABLE livestock_ratings (
    id         uuid PRIMARY KEY,
    request_id uuid         NOT NULL REFERENCES livestock_requests (id) ON DELETE CASCADE,
    rated_id   uuid         NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    by_seller  boolean      NOT NULL,
    rater_name varchar(150) NOT NULL,
    stars      smallint     NOT NULL CHECK (stars BETWEEN 1 AND 5),
    comment    varchar(500),
    created_at timestamp(6) NOT NULL,
    UNIQUE (request_id, by_seller)
);
CREATE INDEX idx_livestock_ratings_rated ON livestock_ratings (rated_id, created_at DESC);

-- The bought animal an investment is the cost of, once per crop. A removed investment does not count.
ALTER TABLE investment ADD COLUMN livestock_request_id uuid REFERENCES livestock_requests (id) ON DELETE SET NULL;
CREATE UNIQUE INDEX uk_investment_livestock_crop ON investment (livestock_request_id, cycle_id) WHERE is_active;

COMMIT;
