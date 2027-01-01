-- Agri shops: shop owners sell fertilizers, pesticides, seeds, tractors, equipment, irrigation and more to farmers.
--
-- Adds thirteen new tables, two sequences and the SHOP_OWNER role, and one column to investment. No existing row
-- changes. Needs 2027-01-09-pincodes.sql. Run once, before starting a backend with the shop module (ddl-auto is
-- "validate"); an older backend goes on working with it.
--
-- Undo, which deletes all shops, products and orders:
--   ALTER TABLE investment DROP COLUMN shop_order_id;
--   DROP TABLE shop_events, shop_reports, shop_ratings, shop_enquiries, shop_order_lines, shop_orders, shop_photos,
--              shop_products, shop_licence_documents, shop_licences, shops, shop_categories, shop_licence_types CASCADE;
--   DROP SEQUENCE shop_order_number_seq, shop_enquiry_number_seq;
--   DELETE FROM roles WHERE name = 'SHOP_OWNER';   -- only while no user has the role
BEGIN;

INSERT INTO roles (role_id, name)
SELECT gen_random_uuid(), 'SHOP_OWNER'
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'SHOP_OWNER');

-- What an admin checks. BUSINESS is needed by every shop, the others for their categories.
CREATE TABLE shop_licence_types (
    code     varchar(20) PRIMARY KEY,
    name_en  varchar(100) NOT NULL,
    name_te  varchar(100) NOT NULL,
    name_hi  varchar(100) NOT NULL,
    position smallint     NOT NULL
);

-- What shops sell. A new category is only a new row.
CREATE TABLE shop_categories (
    code         varchar(20) PRIMARY KEY,
    name_en      varchar(100) NOT NULL,
    name_te      varchar(100) NOT NULL,
    name_hi      varchar(100) NOT NULL,
    licence_code varchar(20) REFERENCES shop_licence_types (code),       -- needed besides BUSINESS
    has_expiry   boolean      NOT NULL,                    -- the last day of use must be told
    is_poison    boolean      NOT NULL,                    -- registration number and colour of the label must be told
    by_enquiry   boolean      NOT NULL,                    -- farmers can ask for a price, so it may be left out
    position     smallint     NOT NULL,
    is_active    boolean      NOT NULL DEFAULT true
);

CREATE TABLE shops (
    id              uuid PRIMARY KEY,
    owner_id        uuid         NOT NULL UNIQUE REFERENCES users (user_id) ON DELETE CASCADE,
    name            varchar(150) NOT NULL,
    phone           varchar(10)  NOT NULL,                 -- farmers see it
    about           varchar(1000),
    pincode         varchar(6)   NOT NULL REFERENCES pincodes (pincode),
    place           varchar(300) NOT NULL,
    opens_at        time(6)      NOT NULL,
    closes_at       time(6)      NOT NULL,
    closed_weekday  smallint CHECK (closed_weekday BETWEEN 1 AND 7),     -- 1 is Monday
    delivery_km     smallint CHECK (delivery_km BETWEEN 1 AND 300),      -- null when farmers must come
    delivery_charge numeric(10, 2) CHECK (delivery_charge > 0),          -- null when it is free
    free_from       numeric(12, 2) CHECK (free_from > 0),                -- delivery is free from this total
    is_open         boolean      NOT NULL DEFAULT true,    -- false while it takes no new orders
    rating_total    integer      NOT NULL DEFAULT 0,
    rating_count    integer      NOT NULL DEFAULT 0,
    created_at      timestamp(6) NOT NULL,
    updated_at      timestamp(6) NOT NULL,
    CHECK (closes_at > opens_at)
);

CREATE TABLE shop_licences (
    id           uuid PRIMARY KEY,
    shop_id      uuid         NOT NULL REFERENCES shops (id) ON DELETE CASCADE,
    type_code    varchar(20)  NOT NULL REFERENCES shop_licence_types (code),
    number       varchar(60)  NOT NULL,
    valid_until  date,                                     -- null when it does not end
    status       varchar(10)  NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'STOPPED')),
    status_note  varchar(300),
    active_until date,                                     -- farmers see its products until this day, also while a
                                                           -- renewed licence waits; null before the first approval
    end_told     date,                                     -- the last day the owner was reminded of
    submitted_at timestamp(6) NOT NULL,
    UNIQUE (shop_id, type_code)
);
CREATE INDEX idx_shop_licences_status ON shop_licences (status, submitted_at);

-- Photo of the licence, deleted with the decision of the admin
CREATE TABLE shop_licence_documents (
    licence_id uuid PRIMARY KEY REFERENCES shop_licences (id) ON DELETE CASCADE,
    image      bytea NOT NULL
);

CREATE TABLE shop_products (
    id              uuid PRIMARY KEY,
    shop_id         uuid         NOT NULL REFERENCES shops (id) ON DELETE CASCADE,
    category_code   varchar(20)  NOT NULL REFERENCES shop_categories (code),
    name            varchar(120) NOT NULL,
    brand           varchar(100),
    composition     varchar(200),                          -- active ingredient, grade or variety
    description     varchar(2000),
    used_for        varchar(300),                          -- crops, pests or work, also searched
    pack            varchar(60)  NOT NULL,                 -- "50 kg bag", "1 piece"
    mrp             numeric(12, 2) CHECK (mrp > 0),        -- the printed highest price
    price           numeric(12, 2) CHECK (price > 0),      -- null when farmers have to ask
    stock           integer      NOT NULL CHECK (stock BETWEEN 0 AND 1000000),
    pickup_only     boolean      NOT NULL,                 -- such as subsidised fertilizer
    expires_on      date,
    registration_no varchar(60),                           -- of a pesticide, so that farmers can check it
    label_colour    varchar(6) CHECK (label_colour IN ('RED', 'YELLOW', 'BLUE', 'GREEN')),
    status          varchar(10)  NOT NULL CHECK (status IN ('ACTIVE', 'PAUSED', 'CLOSED', 'REMOVED')),
    status_note     varchar(300),                          -- why an admin removed it
    created_at      timestamp(6) NOT NULL,
    updated_at      timestamp(6) NOT NULL,
    CHECK (price <= mrp)
);
CREATE INDEX idx_shop_products_shop ON shop_products (shop_id, status);
CREATE INDEX idx_shop_products_category ON shop_products (category_code, status);

CREATE TABLE shop_photos (
    id         uuid PRIMARY KEY,
    product_id uuid         NOT NULL REFERENCES shop_products (id) ON DELETE CASCADE,
    image      bytea        NOT NULL,
    created_at timestamp(6) NOT NULL
);
CREATE INDEX idx_shop_photos_product ON shop_photos (product_id, created_at);

-- A farmer asks for the price of a tractor or machine. Phones are known at once, as both want to talk.
CREATE SEQUENCE shop_enquiry_number_seq START 1001;

CREATE TABLE shop_enquiries (
    id           uuid PRIMARY KEY,
    enquiry_no   bigint       NOT NULL UNIQUE,
    product_id   uuid         NOT NULL REFERENCES shop_products (id) ON DELETE CASCADE,
    farmer_id    uuid         NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    farmer_name  varchar(150) NOT NULL,
    farmer_phone varchar(20)  NOT NULL,
    quantity     integer      NOT NULL CHECK (quantity > 0),
    needs_loan   boolean      NOT NULL,
    gives_old    boolean      NOT NULL,                    -- wants to give an old machine in exchange
    message      varchar(500),
    price        numeric(12, 2) CHECK (price > 0),         -- the answer, for one piece
    answer       varchar(500),
    valid_until  date,
    status       varchar(10)  NOT NULL CHECK (status IN ('OPEN', 'ANSWERED', 'ORDERED', 'CLOSED', 'EXPIRED')),
    created_at   timestamp(6) NOT NULL,
    updated_at   timestamp(6) NOT NULL
);
CREATE INDEX idx_shop_enquiries_product ON shop_enquiries (product_id, status);
CREATE INDEX idx_shop_enquiries_farmer ON shop_enquiries (farmer_id, created_at DESC);

-- Names, phones and prices stay as they were when it was ordered
CREATE SEQUENCE shop_order_number_seq START 1001;

CREATE TABLE shop_orders (
    id              uuid PRIMARY KEY,
    order_no        bigint         NOT NULL UNIQUE,
    shop_id         uuid           NOT NULL REFERENCES shops (id) ON DELETE CASCADE,
    enquiry_id      uuid UNIQUE REFERENCES shop_enquiries (id) ON DELETE SET NULL,
    farmer_id       uuid           NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    farmer_name     varchar(150)   NOT NULL,
    farmer_phone    varchar(20)    NOT NULL,
    is_delivery     boolean        NOT NULL,
    pincode         varchar(6) REFERENCES pincodes (pincode),            -- where it goes, only for a delivery
    place           varchar(300),
    delivery_charge numeric(10, 2) NOT NULL DEFAULT 0,
    amount          numeric(14, 2) NOT NULL,               -- with the delivery
    paid_at         timestamp(6),
    note            varchar(500),
    status          varchar(10)    NOT NULL CHECK (status IN ('PLACED', 'ACCEPTED', 'READY', 'COMPLETED', 'DECLINED',
                                                              'CANCELLED', 'EXPIRED')),
    reason_note     varchar(300),
    answer_by       timestamp(6)   NOT NULL,
    created_at      timestamp(6)   NOT NULL,
    updated_at      timestamp(6)   NOT NULL,
    CHECK (is_delivery = (pincode IS NOT NULL AND place IS NOT NULL))
);
CREATE INDEX idx_shop_orders_shop ON shop_orders (shop_id, status);
CREATE INDEX idx_shop_orders_farmer ON shop_orders (farmer_id, created_at DESC);

CREATE TABLE shop_order_lines (
    id         uuid PRIMARY KEY,
    order_id   uuid           NOT NULL REFERENCES shop_orders (id) ON DELETE CASCADE,
    product_id uuid           NOT NULL REFERENCES shop_products (id),
    name       varchar(120)   NOT NULL,
    pack       varchar(60)    NOT NULL,
    price      numeric(12, 2) NOT NULL,
    quantity   integer        NOT NULL CHECK (quantity > 0),
    position   smallint       NOT NULL,
    UNIQUE (order_id, product_id)
);
CREATE INDEX idx_shop_order_lines_product ON shop_order_lines (product_id);

CREATE TABLE shop_ratings (
    order_id    uuid PRIMARY KEY REFERENCES shop_orders (id) ON DELETE CASCADE,
    shop_id     uuid         NOT NULL REFERENCES shops (id) ON DELETE CASCADE,
    farmer_name varchar(150) NOT NULL,
    stars       smallint     NOT NULL CHECK (stars BETWEEN 1 AND 5),
    comment     varchar(500),
    created_at  timestamp(6) NOT NULL
);
CREATE INDEX idx_shop_ratings_shop ON shop_ratings (shop_id, created_at DESC);

-- Farmers tell admins about products that are not right
CREATE TABLE shop_reports (
    id          uuid PRIMARY KEY,
    product_id  uuid         NOT NULL REFERENCES shop_products (id) ON DELETE CASCADE,
    reporter_id uuid         NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    reason      varchar(15)  NOT NULL CHECK (reason IN ('FAKE', 'EXPIRED', 'OVER_MRP', 'FORBIDDEN', 'WRONG_DETAILS',
                                                        'OTHER')),
    note        varchar(300),
    is_handled  boolean      NOT NULL DEFAULT false,
    created_at  timestamp(6) NOT NULL,
    UNIQUE (product_id, reporter_id)
);
CREATE INDEX idx_shop_reports_open ON shop_reports (product_id) WHERE NOT is_handled;

-- The history of an order or enquiry, which is also what the other side is told
CREATE TABLE shop_events (
    id           uuid PRIMARY KEY,
    type         varchar(20)  NOT NULL,
    shop_id      uuid         NOT NULL REFERENCES shops (id) ON DELETE CASCADE,
    order_id     uuid REFERENCES shop_orders (id) ON DELETE CASCADE,
    enquiry_id   uuid REFERENCES shop_enquiries (id) ON DELETE CASCADE,
    product_id   uuid REFERENCES shop_products (id) ON DELETE CASCADE,
    title        varchar(150) NOT NULL,                    -- the product, licence or order it is about
    recipient_id uuid         NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    person       varchar(150),
    is_read      boolean      NOT NULL DEFAULT false,
    created_at   timestamp(6) NOT NULL
);
CREATE INDEX idx_shop_events_recipient ON shop_events (recipient_id, created_at DESC);
CREATE INDEX idx_shop_events_order ON shop_events (order_id);

-- The order an investment is the cost of, once per crop. A removed investment does not count.
ALTER TABLE investment ADD COLUMN shop_order_id uuid REFERENCES shop_orders (id) ON DELETE SET NULL;
CREATE UNIQUE INDEX uk_investment_shop_order_crop ON investment (shop_order_id, cycle_id) WHERE is_active;

INSERT INTO shop_licence_types (code, name_en, name_te, name_hi, position) VALUES
    ('BUSINESS', 'GST or shop registration', 'GST లేదా షాపు రిజిస్ట్రేషన్', 'GST या दुकान का पंजीकरण', 1),
    ('SEED', 'Seed licence', 'విత్తన లైసెన్స్', 'बीज लाइसेंस', 2),
    ('FERTILIZER', 'Fertilizer dealer licence', 'ఎరువుల డీలర్ లైసెన్స్', 'उर्वरक विक्रेता लाइसेंस', 3),
    ('PESTICIDE', 'Pesticide licence', 'పురుగుమందుల లైసెన్స్', 'कीटनाशक लाइसेंस', 4);

INSERT INTO shop_categories (code, name_en, name_te, name_hi, licence_code, has_expiry, is_poison, by_enquiry, position)
VALUES
    ('FERTILIZER', 'Fertilizers', 'ఎరువులు', 'उर्वरक', 'FERTILIZER', false, false, false, 1),
    ('PESTICIDE', 'Pesticides', 'పురుగుమందులు', 'कीटनाशक', 'PESTICIDE', true, true, false, 2),
    ('SEED', 'Seeds', 'విత్తనాలు', 'बीज', 'SEED', true, false, false, 3),
    ('ORGANIC', 'Organic and bio fertilizers', 'సేంద్రియ, జీవ ఎరువులు', 'जैविक खाद', 'FERTILIZER', false, false, false, 4),
    ('TRACTOR', 'Tractors', 'ట్రాక్టర్లు', 'ट्रैक्टर', NULL, false, false, true, 5),
    ('EQUIPMENT', 'Tractor equipment', 'ట్రాక్టర్ పరికరాలు', 'ट्रैक्टर के उपकरण', NULL, false, false, true, 6),
    ('MACHINE', 'Power tillers and harvesters', 'పవర్ టిల్లర్లు, కోత యంత్రాలు', 'पावर टिलर और कटाई मशीनें', NULL, false, false, true, 7),
    ('IRRIGATION', 'Drip, sprinklers and pipes', 'డ్రిప్, స్ప్రింక్లర్లు, పైపులు', 'ड्रिप, स्प्रिंकलर और पाइप', NULL, false, false, true, 8),
    ('PUMP', 'Motors and pumps', 'మోటార్లు, పంపులు', 'मोटर और पंप', NULL, false, false, true, 9),
    ('SPRAYER', 'Sprayers', 'స్ప్రేయర్లు', 'स्प्रेयर', NULL, false, false, false, 10),
    ('TOOLS', 'Hand tools and spare parts', 'చేతి పనిముట్లు, విడిభాగాలు', 'हाथ के औज़ार और पुर्ज़े', NULL, false, false, false, 11),
    ('FENCING', 'Fencing and nets', 'కంచె, వలలు', 'बाड़ और जाली', NULL, false, false, true, 12),
    ('PACKING', 'Tarpaulins, bags and crates', 'టార్పాలిన్లు, సంచులు, క్రేట్లు', 'तिरपाल, बोरे और क्रेट', NULL, false, false, false, 13),
    ('FEED', 'Animal feed', 'పశువుల దాణా', 'पशु आहार', NULL, false, false, false, 14),
    ('OTHER', 'Other farm goods', 'ఇతర వ్యవసాయ సామగ్రి', 'खेती का दूसरा सामान', NULL, false, false, false, 15);

COMMIT;
