-- Rent & Buy: farmers rent out or sell things to other farmers, such as tractors, motors, pipes and wires.
--
-- Adds seven new tables and changes no others. Needs 2027-01-09-pincodes.sql. Run once, before starting a backend with
-- the exchange module (ddl-auto is "validate"); an older backend goes on working with it.
--
-- Undo, which deletes everything that was offered:
--   DROP TABLE exchange_reports, exchange_events, exchange_ratings, exchange_deals, exchange_photos, exchange_items,
--              exchange_kinds;
--   DROP SEQUENCE exchange_deal_number_seq;
BEGIN;

-- What can be offered. A new kind is only a new row.
CREATE TABLE exchange_kinds (
    code         varchar(30) PRIMARY KEY,
    name_en      varchar(100) NOT NULL,
    name_te      varchar(100) NOT NULL,
    name_hi      varchar(100) NOT NULL,
    needs_papers boolean      NOT NULL DEFAULT false,      -- has an RC, which the buyer should check
    position     smallint     NOT NULL,
    is_active    boolean      NOT NULL DEFAULT true
);

CREATE TABLE exchange_items (
    id             uuid PRIMARY KEY,
    owner_id       uuid         NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    owner_name     varchar(150) NOT NULL,
    kind_code      varchar(30)  NOT NULL REFERENCES exchange_kinds (code),
    title          varchar(100) NOT NULL,
    description    varchar(1000),
    item_condition varchar(15)  NOT NULL CHECK (item_condition IN ('NEW', 'GOOD', 'USED', 'NEEDS_REPAIR')),
    bought_year    smallint,
    quantity       integer      NOT NULL CHECK (quantity BETWEEN 0 AND 10000),  -- pieces still there, sold ones are gone
    pincode        varchar(6)   NOT NULL REFERENCES pincodes (pincode),
    place          varchar(300) NOT NULL,                  -- only shown after the owner agreed
    rent_price     numeric(12, 2) CHECK (rent_price > 0),  -- per piece and day, null when not for rent
    deposit        numeric(12, 2) CHECK (deposit > 0),     -- per piece, for renting
    sale_price     numeric(12, 2) CHECK (sale_price > 0),  -- per piece, null when not for sale
    is_negotiable  boolean      NOT NULL DEFAULT false,    -- buyers can offer another price
    status         varchar(10)  NOT NULL CHECK (status IN ('ACTIVE', 'PAUSED', 'CLOSED', 'REMOVED')),
    status_note    varchar(300),                           -- why an admin removed it
    created_at     timestamp(6) NOT NULL,
    updated_at     timestamp(6) NOT NULL,
    CHECK (rent_price IS NOT NULL OR sale_price IS NOT NULL)
);
CREATE INDEX idx_exchange_items_owner ON exchange_items (owner_id, created_at DESC);
CREATE INDEX idx_exchange_items_search ON exchange_items (status, kind_code);

CREATE TABLE exchange_photos (
    id         uuid PRIMARY KEY,
    item_id    uuid         NOT NULL REFERENCES exchange_items (id) ON DELETE CASCADE,
    image      bytea        NOT NULL,
    created_at timestamp(6) NOT NULL
);
CREATE INDEX idx_exchange_photos_item ON exchange_photos (item_id, created_at);

-- Renting or buying one item. Names, phones and prices stay as they were when it was asked for.
CREATE SEQUENCE exchange_deal_number_seq START 1001;

CREATE TABLE exchange_deals (
    id             uuid PRIMARY KEY,
    deal_no        bigint         NOT NULL UNIQUE,
    item_id        uuid           NOT NULL REFERENCES exchange_items (id) ON DELETE CASCADE,
    type           varchar(5)     NOT NULL CHECK (type IN ('RENT', 'SALE')),
    taker_id       uuid           NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    taker_name     varchar(150)   NOT NULL,
    taker_phone    varchar(20)    NOT NULL,
    owner_phone    varchar(20)    NOT NULL,
    quantity       integer        NOT NULL CHECK (quantity > 0),
    from_day       date,
    to_day         date,                                   -- the last day, it comes back on this day
    price          numeric(12, 2) NOT NULL,                -- per piece, for renting also per day
    deposit        numeric(14, 2),                         -- for all pieces
    amount         numeric(14, 2) NOT NULL,
    final_amount   numeric(14, 2),
    paid_at        timestamp(6),
    note           varchar(500),
    status         varchar(11)    NOT NULL CHECK (status IN ('REQUESTED', 'ACCEPTED', 'HANDED_OVER', 'COMPLETED',
                                                             'DECLINED', 'CANCELLED', 'EXPIRED')),
    reason_note    varchar(300),
    answer_by      timestamp(6)   NOT NULL,
    accepted_at    timestamp(6),
    created_at     timestamp(6)   NOT NULL,
    updated_at     timestamp(6)   NOT NULL,
    CHECK ((type = 'RENT') = (from_day IS NOT NULL AND to_day IS NOT NULL)),
    CHECK (to_day >= from_day)
);
CREATE INDEX idx_exchange_deals_item ON exchange_deals (item_id, status);
CREATE INDEX idx_exchange_deals_taker ON exchange_deals (taker_id, created_at DESC);

-- Both sides can rate each other once per deal
CREATE TABLE exchange_ratings (
    id         uuid PRIMARY KEY,
    deal_id    uuid         NOT NULL REFERENCES exchange_deals (id) ON DELETE CASCADE,
    rated_id   uuid         NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    by_owner   boolean      NOT NULL,
    rater_name varchar(150) NOT NULL,
    stars      smallint     NOT NULL CHECK (stars BETWEEN 1 AND 5),
    comment    varchar(500),
    created_at timestamp(6) NOT NULL,
    UNIQUE (deal_id, by_owner)
);
CREATE INDEX idx_exchange_ratings_rated ON exchange_ratings (rated_id, created_at DESC);

-- The history of a deal, which is also what the other side is told
CREATE TABLE exchange_events (
    id           uuid PRIMARY KEY,
    type         varchar(20)  NOT NULL,
    deal_id      uuid REFERENCES exchange_deals (id) ON DELETE CASCADE,
    item_id      uuid         NOT NULL REFERENCES exchange_items (id) ON DELETE CASCADE,
    recipient_id uuid         NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    person       varchar(150),
    is_read      boolean      NOT NULL DEFAULT false,
    created_at   timestamp(6) NOT NULL
);
CREATE INDEX idx_exchange_events_recipient ON exchange_events (recipient_id, created_at DESC);
CREATE INDEX idx_exchange_events_deal ON exchange_events (deal_id);

-- Farmers tell admins about items that are not right
CREATE TABLE exchange_reports (
    id          uuid PRIMARY KEY,
    item_id     uuid         NOT NULL REFERENCES exchange_items (id) ON DELETE CASCADE,
    reporter_id uuid         NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    reason      varchar(15)  NOT NULL CHECK (reason IN ('FAKE', 'STOLEN', 'FORBIDDEN', 'WRONG_DETAILS', 'OTHER')),
    note        varchar(300),
    is_handled  boolean      NOT NULL DEFAULT false,
    created_at  timestamp(6) NOT NULL,
    UNIQUE (item_id, reporter_id)
);
CREATE INDEX idx_exchange_reports_open ON exchange_reports (item_id) WHERE NOT is_handled;

INSERT INTO exchange_kinds (code, name_en, name_te, name_hi, needs_papers, position) VALUES
    ('TRACTOR', 'Tractors', 'ట్రాక్టర్లు', 'ट्रैक्टर', true, 1),
    ('EQUIPMENT', 'Tractor equipment', 'ట్రాక్టర్ పరికరాలు', 'ट्रैक्टर के उपकरण', false, 2),
    ('MOTOR', 'Motors and pumps', 'మోటార్లు, పంపులు', 'मोटर और पंप', false, 3),
    ('PIPES', 'Pipes and irrigation', 'పైపులు, నీటిపారుదల', 'पाइप और सिंचाई', false, 4),
    ('WIRES', 'Wires and electrical', 'వైర్లు, విద్యుత్ సామగ్రి', 'तार और बिजली का सामान', false, 5),
    ('SPRAYER', 'Sprayers', 'స్ప్రేయర్లు', 'स्प्रेयर', false, 6),
    ('HARVEST', 'Threshers and harvesting', 'నూర్పిడి, కోత యంత్రాలు', 'थ्रेशर और कटाई की मशीनें', false, 7),
    ('TOOLS', 'Hand tools', 'చేతి పనిముట్లు', 'हाथ के औज़ार', false, 8),
    ('STORAGE', 'Tarpaulins, crates and storage', 'టార్పాలిన్లు, క్రేట్లు, నిల్వ', 'तिरपाल, क्रेट और भंडारण', false, 9),
    ('OTHER', 'Other farm things', 'ఇతర వ్యవసాయ వస్తువులు', 'खेती का दूसरा सामान', false, 10);

COMMIT;
