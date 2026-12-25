-- E-Market: farmers sell produce to verified buyers.
-- Adds new tables, one sequence and the BUYER role. Changes nothing that exists.
-- Run once, before starting a backend that has the market module.
--
-- Quantities are in quintals (100 kg) and prices in rupees per quintal everywhere.
--
-- Undo with:
--   DROP TABLE market_notifications, market_disputes, market_ratings, market_payouts, market_payments,
--              market_shipments, market_order_items, market_orders, market_samples, market_offers,
--              market_listing_files, market_listings, market_verifications, market_profiles, crop_msp;
--   DROP SEQUENCE market_order_number_seq;
--   DELETE FROM roles WHERE name = 'BUYER';   -- only while no user has the role
BEGIN;

INSERT INTO roles (role_id, name)
SELECT gen_random_uuid(), 'BUYER'
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'BUYER');

-- Minimum Support Prices announced by the government -------------------------------------------

CREATE TABLE crop_msp (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    crop_id        uuid          NOT NULL REFERENCES crops (id),
    season         varchar(20)   NOT NULL,           -- "2026-27"
    price          numeric(12, 2) NOT NULL CHECK (price > 0),
    effective_from date          NOT NULL,
    UNIQUE (crop_id, effective_from)
);

-- Kharif 2026-27: PIB release 2260618 (13 May 2026). Rice is the price of common paddy, sorghum of
-- hybrid jowar and cotton of the medium staple.
-- Rabi 2026-27 and 2027-28: PIB release 2316941 (30 September 2026).
INSERT INTO crop_msp (crop_id, season, price, effective_from)
SELECT c.id, m.season, m.price, m.effective_from::date
FROM (VALUES
    ('101700',  '2026-27',  2441, '2026-10-01'),  -- Rice
    ('101702',  '2026-27',  2441, '2026-10-01'),  -- Rice, non-basmati
    ('101800',  '2026-27',  4023, '2026-10-01'),  -- Sorghum (jowar)
    ('101300',  '2026-27',  2900, '2026-10-01'),  -- Pearl millet (bajra)
    ('100400',  '2026-27',  5205, '2026-10-01'),  -- Finger millet (ragi)
    ('101000',  '2026-27',  2410, '2026-10-01'),  -- Maize
    ('201200',  '2026-27',  8450, '2026-10-01'),  -- Pigeon pea (tur)
    ('201100',  '2026-27',  8780, '2026-10-01'),  -- Mungbean (moong)
    ('201400',  '2026-27',  8200, '2026-10-01'),  -- Urdbean (urad)
    ('800400',  '2026-27',  7517, '2026-10-01'),  -- Groundnut
    ('801300',  '2026-27',  8343, '2026-10-01'),  -- Sunflower
    ('801200',  '2026-27',  5708, '2026-10-01'),  -- Soybean
    ('801100',  '2026-27', 10346, '2026-10-01'),  -- Sesame
    ('800800',  '2026-27', 10052, '2026-10-01'),  -- Nigerseed
    ('900500',  '2026-27',  8267, '2026-10-01'),  -- Tetraploid cotton
    ('101900',  '2026-27',  2585, '2026-04-01'),  -- Wheat
    ('101901',  '2026-27',  2585, '2026-04-01'),  -- Wheat, bread
    ('101902',  '2026-27',  2585, '2026-04-01'),  -- Wheat, durum
    ('100100',  '2026-27',  2150, '2026-04-01'),  -- Barley
    ('200400',  '2026-27',  5875, '2026-04-01'),  -- Chickpea (gram)
    ('200900',  '2026-27',  7000, '2026-04-01'),  -- Lentil
    ('800500',  '2026-27',  6200, '2026-04-01'),  -- Indian mustard
    ('800900',  '2026-27',  6200, '2026-04-01'),  -- Rapeseed
    ('801000',  '2026-27',  6540, '2026-04-01'),  -- Safflower
    ('101900',  '2027-28',  2610, '2027-04-01'),
    ('101901',  '2027-28',  2610, '2027-04-01'),
    ('101902',  '2027-28',  2610, '2027-04-01'),
    ('100100',  '2027-28',  2286, '2027-04-01'),
    ('200400',  '2027-28',  5958, '2027-04-01'),
    ('200900',  '2027-28',  7390, '2027-04-01'),
    ('800500',  '2027-28',  6613, '2027-04-01'),
    ('800900',  '2027-28',  6613, '2027-04-01'),
    ('801000',  '2027-28',  7215, '2027-04-01')
) AS m (crop_code, season, price, effective_from)
JOIN crops c ON c.crop_code = m.crop_code;

-- People ----------------------------------------------------------------------------------------

-- One per user, for selling and buying. Farmers get theirs with the first listing.
CREATE TABLE market_profiles (
    user_id             uuid PRIMARY KEY REFERENCES users (user_id),
    display_name        varchar(150) NOT NULL,
    buyer_type          varchar(20),
    address             varchar(500),
    district_id         uuid REFERENCES districts (id),
    state_id            uuid REFERENCES states (id),
    upi_id              varchar(100),                -- where payouts and refunds go
    verification_status varchar(20)  NOT NULL DEFAULT 'NOT_SUBMITTED',
    verification_note   varchar(300),
    rating_total        integer      NOT NULL DEFAULT 0,
    rating_count        integer      NOT NULL DEFAULT 0,
    created_at          timestamp(6) NOT NULL,
    updated_at          timestamp(6) NOT NULL
);
CREATE INDEX idx_market_profiles_verification ON market_profiles (verification_status);

-- The document waits here for a decision and is deleted with it, so no identity papers are kept.
CREATE TABLE market_verifications (
    user_id       uuid PRIMARY KEY REFERENCES market_profiles (user_id) ON DELETE CASCADE,
    document_type varchar(20)  NOT NULL,
    document      bytea        NOT NULL,
    submitted_at  timestamp(6) NOT NULL
);

-- Listings --------------------------------------------------------------------------------------

CREATE TABLE market_listings (
    id                 uuid PRIMARY KEY,
    seller_id          uuid           NOT NULL REFERENCES market_profiles (user_id),
    crop_id            uuid           NOT NULL REFERENCES crops (id),
    variety            varchar(100),
    quantity           numeric(12, 2) NOT NULL CHECK (quantity >= 0),   -- still for sale
    min_order_quantity numeric(12, 2) NOT NULL CHECK (min_order_quantity > 0),
    price              numeric(12, 2) NOT NULL CHECK (price > 0),
    negotiable         boolean        NOT NULL,
    grade              varchar(5)     NOT NULL,
    moisture           numeric(4, 1) CHECK (moisture BETWEEN 0 AND 100),
    organic            boolean        NOT NULL,
    harvest_date       date,
    available_from     date           NOT NULL,
    description        varchar(1000),
    village_id         uuid           NOT NULL REFERENCES villages (id),
    district_id        uuid           NOT NULL REFERENCES districts (id),
    state_id           uuid           NOT NULL REFERENCES states (id),
    status             varchar(10)    NOT NULL,
    inspection_status  varchar(10)    NOT NULL,
    inspection_note    varchar(500),
    inspected_at       timestamp(6),
    created_at         timestamp(6)   NOT NULL,
    updated_at         timestamp(6)   NOT NULL
);
CREATE INDEX idx_market_listings_seller ON market_listings (seller_id, created_at DESC);
CREATE INDEX idx_market_listings_on_sale ON market_listings (crop_id, state_id, district_id, price)
    WHERE status = 'ACTIVE' AND quantity > 0;
CREATE INDEX idx_market_listings_inspection ON market_listings (inspection_status)
    WHERE inspection_status = 'REQUESTED';

CREATE TABLE market_listing_files (
    id         uuid PRIMARY KEY,
    listing_id uuid         NOT NULL REFERENCES market_listings (id) ON DELETE CASCADE,
    kind       varchar(20)  NOT NULL,
    image      bytea        NOT NULL,
    created_at timestamp(6) NOT NULL
);
CREATE INDEX idx_market_listing_files_listing ON market_listing_files (listing_id, created_at);

CREATE TABLE market_offers (
    id            uuid PRIMARY KEY,
    listing_id    uuid           NOT NULL REFERENCES market_listings (id),
    buyer_id      uuid           NOT NULL REFERENCES market_profiles (user_id),
    quantity      numeric(12, 2) NOT NULL CHECK (quantity > 0),
    price         numeric(12, 2) NOT NULL CHECK (price > 0),
    counter_price numeric(12, 2) CHECK (counter_price > 0),
    message       varchar(300),
    status        varchar(10)    NOT NULL,
    expires_at    timestamp(6)   NOT NULL,
    created_at    timestamp(6)   NOT NULL,
    updated_at    timestamp(6)   NOT NULL
);
CREATE INDEX idx_market_offers_listing ON market_offers (listing_id);
CREATE INDEX idx_market_offers_buyer ON market_offers (buyer_id, created_at DESC);
CREATE UNIQUE INDEX uk_market_offers_open ON market_offers (listing_id, buyer_id)
    WHERE status IN ('PENDING', 'COUNTERED');

CREATE TABLE market_samples (
    id         uuid PRIMARY KEY,
    listing_id uuid         NOT NULL REFERENCES market_listings (id),
    buyer_id   uuid         NOT NULL REFERENCES market_profiles (user_id),
    address    varchar(500) NOT NULL,
    status     varchar(10)  NOT NULL,
    created_at timestamp(6) NOT NULL,
    updated_at timestamp(6) NOT NULL
);
CREATE INDEX idx_market_samples_listing ON market_samples (listing_id);
CREATE INDEX idx_market_samples_buyer ON market_samples (buyer_id, created_at DESC);
CREATE UNIQUE INDEX uk_market_samples_open ON market_samples (listing_id, buyer_id) WHERE status = 'REQUESTED';

-- Orders ----------------------------------------------------------------------------------------

CREATE SEQUENCE market_order_number_seq START 1001;

-- One order of one crop from one state, split over one or more farmers (market_order_items).
CREATE TABLE market_orders (
    id               uuid PRIMARY KEY,
    order_number     bigint         NOT NULL UNIQUE DEFAULT nextval('market_order_number_seq'),
    buyer_id         uuid           NOT NULL REFERENCES market_profiles (user_id),
    crop_id          uuid           NOT NULL REFERENCES crops (id),
    state_id         uuid           NOT NULL REFERENCES states (id),
    delivery_address varchar(500)   NOT NULL,
    total            numeric(14, 2) NOT NULL CHECK (total >= 0),
    status           varchar(20)    NOT NULL,
    due_at           timestamp(6),                   -- when the current step runs out
    created_at       timestamp(6)   NOT NULL,
    updated_at       timestamp(6)   NOT NULL
);
CREATE INDEX idx_market_orders_buyer ON market_orders (buyer_id, created_at DESC);
CREATE INDEX idx_market_orders_status ON market_orders (status, due_at);

CREATE TABLE market_order_items (
    id         uuid PRIMARY KEY,
    order_id   uuid           NOT NULL REFERENCES market_orders (id),
    listing_id uuid           NOT NULL REFERENCES market_listings (id),
    seller_id  uuid           NOT NULL REFERENCES market_profiles (user_id),
    quantity   numeric(12, 2) NOT NULL CHECK (quantity > 0),
    price      numeric(12, 2) NOT NULL CHECK (price > 0),
    amount     numeric(14, 2) NOT NULL CHECK (amount > 0),
    variety    varchar(100),                         -- as listed when ordering
    grade      varchar(5)     NOT NULL,
    status     varchar(15)    NOT NULL
);
CREATE INDEX idx_market_order_items_order ON market_order_items (order_id);
CREATE INDEX idx_market_order_items_seller ON market_order_items (seller_id);
CREATE INDEX idx_market_order_items_listing ON market_order_items (listing_id);

CREATE TABLE market_shipments (
    order_id       uuid PRIMARY KEY REFERENCES market_orders (id),
    pickup_date    date         NOT NULL,
    vehicle_number varchar(20)  NOT NULL,
    driver_name    varchar(100) NOT NULL,
    driver_phone   varchar(15)  NOT NULL,
    departed_at    timestamp(6),
    delivered_at   timestamp(6)
);

-- Money the buyer sent. HELD means it arrived and waits for the delivery.
CREATE TABLE market_payments (
    id           uuid PRIMARY KEY,
    order_id     uuid           NOT NULL REFERENCES market_orders (id),
    amount       numeric(14, 2) NOT NULL CHECK (amount > 0),
    reference    varchar(50)    NOT NULL,
    status       varchar(10)    NOT NULL,
    note         varchar(300),
    submitted_at timestamp(6)   NOT NULL,
    decided_at   timestamp(6)
);
CREATE INDEX idx_market_payments_order ON market_payments (order_id);
CREATE INDEX idx_market_payments_status ON market_payments (status);
-- The same transfer cannot pay for two orders
CREATE UNIQUE INDEX uk_market_payments_reference ON market_payments (upper(reference)) WHERE status <> 'REJECTED';

-- Money to send on: to a farmer after delivery, or back to the buyer.
CREATE TABLE market_payouts (
    id         uuid PRIMARY KEY,
    order_id   uuid           NOT NULL REFERENCES market_orders (id),
    payee_id   uuid           NOT NULL REFERENCES market_profiles (user_id),
    kind       varchar(10)    NOT NULL,
    amount     numeric(14, 2) NOT NULL CHECK (amount > 0),
    status     varchar(10)    NOT NULL,
    reference  varchar(50),
    created_at timestamp(6)   NOT NULL,
    paid_at    timestamp(6)
);
CREATE INDEX idx_market_payouts_order ON market_payouts (order_id);
CREATE INDEX idx_market_payouts_status ON market_payouts (status, created_at);

CREATE TABLE market_ratings (
    order_item_id uuid PRIMARY KEY REFERENCES market_order_items (id),
    seller_id     uuid         NOT NULL REFERENCES market_profiles (user_id),
    buyer_id      uuid         NOT NULL REFERENCES market_profiles (user_id),
    stars         smallint     NOT NULL CHECK (stars BETWEEN 1 AND 5),
    comment       varchar(500),
    created_at    timestamp(6) NOT NULL
);
CREATE INDEX idx_market_ratings_seller ON market_ratings (seller_id, created_at DESC);

CREATE TABLE market_disputes (
    order_id      uuid PRIMARY KEY REFERENCES market_orders (id),
    opened_by     uuid         NOT NULL REFERENCES market_profiles (user_id),
    reason        varchar(20)  NOT NULL,
    description   varchar(1000) NOT NULL,
    photo         bytea,
    status        varchar(10)  NOT NULL,
    resolution    varchar(500),
    refund_amount numeric(14, 2) CHECK (refund_amount >= 0),
    created_at    timestamp(6) NOT NULL,
    resolved_at   timestamp(6)
);
CREATE INDEX idx_market_disputes_status ON market_disputes (status);

-- What happened, for the bell in the app. The app writes the sentence in the user's language.
CREATE TABLE market_notifications (
    id         uuid PRIMARY KEY,
    user_id    uuid         NOT NULL REFERENCES users (user_id),
    type       varchar(30)  NOT NULL,
    order_id   uuid REFERENCES market_orders (id),
    listing_id uuid REFERENCES market_listings (id),
    crop_id    uuid REFERENCES crops (id),
    person     varchar(150),
    amount     numeric(14, 2),
    is_read    boolean      NOT NULL,
    created_at timestamp(6) NOT NULL
);
CREATE INDEX idx_market_notifications_user ON market_notifications (user_id, created_at DESC);

COMMIT;
