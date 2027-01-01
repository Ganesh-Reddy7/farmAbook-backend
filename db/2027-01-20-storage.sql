-- Cold storages and warehouses: owners offer space for crops by the quintal and month, farmers book it.
--
-- Adds nine new tables, one sequence and the STORAGE_OWNER role, and one column to investment. No existing row changes.
-- Needs 2027-01-09-pincodes.sql. Run once, before starting a backend with the storage module (ddl-auto is "validate");
-- an older backend goes on working with it.
--
-- Undo, which deletes all storages and bookings:
--   ALTER TABLE investment DROP COLUMN storage_booking_id;
--   DROP TABLE storage_events, storage_ratings, storage_withdrawals, storage_bookings, storage_photos,
--              storage_documents, storages, storage_types;
--   DROP SEQUENCE storage_booking_number_seq;
--   DELETE FROM roles WHERE name = 'STORAGE_OWNER';   -- only while no user has the role
BEGIN;

INSERT INTO roles (role_id, name)
SELECT gen_random_uuid(), 'STORAGE_OWNER'
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'STORAGE_OWNER');

-- Kinds of storage. A new one is only a new row.
CREATE TABLE storage_types (
    code        varchar(20) PRIMARY KEY,
    name_en     varchar(100) NOT NULL,
    name_te     varchar(100) NOT NULL,
    name_hi     varchar(100) NOT NULL,
    about_en    varchar(200) NOT NULL,
    about_te    varchar(200) NOT NULL,
    about_hi    varchar(200) NOT NULL,
    licence_en  varchar(200) NOT NULL,                     -- the document an admin checks
    licence_te  varchar(200) NOT NULL,
    licence_hi  varchar(200) NOT NULL,
    is_cooled   boolean      NOT NULL,                     -- has a temperature
    position    smallint     NOT NULL,
    is_active   boolean      NOT NULL DEFAULT true
);

CREATE TABLE storages (
    id              uuid PRIMARY KEY,
    owner_id        uuid           NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    type_code       varchar(20)    NOT NULL REFERENCES storage_types (code),
    name            varchar(150)   NOT NULL,
    phone           varchar(10)    NOT NULL,               -- farmers see it, as they go there
    about           varchar(1000),
    goods           varchar(300)   NOT NULL,               -- what can be stored, also searched
    pincode         varchar(6)     NOT NULL REFERENCES pincodes (pincode),
    place           varchar(300)   NOT NULL,
    capacity        numeric(10, 2) NOT NULL CHECK (capacity > 0),        -- quintals
    price           numeric(10, 2) NOT NULL CHECK (price > 0),           -- per quintal and month
    handling        numeric(10, 2) CHECK (handling > 0),                 -- loading and unloading, per quintal, once
    min_quantity    numeric(10, 2) CHECK (min_quantity > 0),
    min_months      smallint       NOT NULL CHECK (min_months BETWEEN 1 AND 24),
    temperature_low  numeric(4, 1),
    temperature_high numeric(4, 1),
    is_insured      boolean        NOT NULL,
    gives_receipt   boolean        NOT NULL,               -- a warehouse receipt that banks lend on
    opens_at        time(6)        NOT NULL,
    closes_at       time(6)        NOT NULL,
    closed_weekday  smallint CHECK (closed_weekday BETWEEN 1 AND 7),     -- 1 is Monday
    licence_number  varchar(60)    NOT NULL,
    status          varchar(10)    NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'STOPPED')),
    status_note     varchar(300),
    is_open         boolean        NOT NULL DEFAULT true,  -- false while the owner takes no new bookings
    rating_total    integer        NOT NULL DEFAULT 0,
    rating_count    integer        NOT NULL DEFAULT 0,
    submitted_at    timestamp(6)   NOT NULL,
    created_at      timestamp(6)   NOT NULL,
    updated_at      timestamp(6)   NOT NULL,
    CHECK (closes_at > opens_at),
    CHECK (temperature_high >= temperature_low)
);
CREATE INDEX idx_storages_owner ON storages (owner_id);
CREATE INDEX idx_storages_status ON storages (status, submitted_at);

-- Photo of the licence, deleted with the decision of the admin
CREATE TABLE storage_documents (
    storage_id uuid PRIMARY KEY REFERENCES storages (id) ON DELETE CASCADE,
    image      bytea NOT NULL
);

CREATE TABLE storage_photos (
    id         uuid PRIMARY KEY,
    storage_id uuid         NOT NULL REFERENCES storages (id) ON DELETE CASCADE,
    image      bytea        NOT NULL,
    created_at timestamp(6) NOT NULL
);
CREATE INDEX idx_storage_photos_storage ON storage_photos (storage_id, created_at);

-- Names, phones and prices stay as they were when the space was asked for
CREATE SEQUENCE storage_booking_number_seq START 1001;

CREATE TABLE storage_bookings (
    id             uuid PRIMARY KEY,
    booking_no     bigint         NOT NULL UNIQUE,
    storage_id     uuid           NOT NULL REFERENCES storages (id) ON DELETE CASCADE,
    farmer_id      uuid           NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    farmer_name    varchar(150)   NOT NULL,
    farmer_phone   varchar(20)    NOT NULL,
    goods          varchar(100)   NOT NULL,
    quantity       numeric(10, 2) NOT NULL CHECK (quantity > 0),         -- quintals, as weighed once it is stored
    bags           integer CHECK (bags > 0),
    from_day       date           NOT NULL,
    months         smallint       NOT NULL CHECK (months BETWEEN 1 AND 60),
    to_day         date           NOT NULL,                -- the last day
    price          numeric(10, 2) NOT NULL,
    handling       numeric(10, 2),
    amount         numeric(14, 2) NOT NULL,                -- for the months agreed
    taken_out      numeric(10, 2) NOT NULL DEFAULT 0,
    lot            varchar(60),                            -- room, rack or lot number
    stored_at      timestamp(6),
    extra_months   smallint CHECK (extra_months BETWEEN 1 AND 24),       -- asked for, not answered yet
    final_amount   numeric(14, 2),
    paid_at        timestamp(6),
    note           varchar(500),
    status         varchar(10)    NOT NULL CHECK (status IN ('REQUESTED', 'ACCEPTED', 'STORED', 'COMPLETED', 'DECLINED',
                                                             'CANCELLED', 'EXPIRED')),
    reason_note    varchar(300),
    answer_by      timestamp(6)   NOT NULL,
    due_told       date,                                   -- the last day both sides were reminded of
    late_told      date,
    created_at     timestamp(6)   NOT NULL,
    updated_at     timestamp(6)   NOT NULL,
    CHECK (to_day >= from_day),
    CHECK (taken_out BETWEEN 0 AND quantity)
);
CREATE INDEX idx_storage_bookings_storage ON storage_bookings (storage_id, status);
CREATE INDEX idx_storage_bookings_farmer ON storage_bookings (farmer_id, created_at DESC);

-- Farmers take their goods out in parts
CREATE TABLE storage_withdrawals (
    id         uuid PRIMARY KEY,
    booking_id uuid           NOT NULL REFERENCES storage_bookings (id) ON DELETE CASCADE,
    quantity   numeric(10, 2) NOT NULL CHECK (quantity > 0),
    note       varchar(300),
    created_at timestamp(6)   NOT NULL
);
CREATE INDEX idx_storage_withdrawals_booking ON storage_withdrawals (booking_id, created_at);

CREATE TABLE storage_ratings (
    booking_id  uuid PRIMARY KEY REFERENCES storage_bookings (id) ON DELETE CASCADE,
    storage_id  uuid         NOT NULL REFERENCES storages (id) ON DELETE CASCADE,
    farmer_name varchar(150) NOT NULL,
    stars       smallint     NOT NULL CHECK (stars BETWEEN 1 AND 5),
    comment     varchar(500),
    created_at  timestamp(6) NOT NULL
);
CREATE INDEX idx_storage_ratings_storage ON storage_ratings (storage_id, created_at DESC);

-- The history of a booking, which is also what the other side is told
CREATE TABLE storage_events (
    id           uuid PRIMARY KEY,
    type         varchar(20)  NOT NULL,
    booking_id   uuid REFERENCES storage_bookings (id) ON DELETE CASCADE,
    storage_id   uuid         NOT NULL REFERENCES storages (id) ON DELETE CASCADE,
    recipient_id uuid         NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    person       varchar(150),
    is_read      boolean      NOT NULL DEFAULT false,
    created_at   timestamp(6) NOT NULL
);
CREATE INDEX idx_storage_events_recipient ON storage_events (recipient_id, created_at DESC);
CREATE INDEX idx_storage_events_booking ON storage_events (booking_id);

-- The storage an investment is the cost of, once per crop. A removed investment does not count.
ALTER TABLE investment ADD COLUMN storage_booking_id uuid REFERENCES storage_bookings (id) ON DELETE SET NULL;
CREATE UNIQUE INDEX uk_investment_storage_crop ON investment (storage_booking_id, cycle_id) WHERE is_active;

INSERT INTO storage_types (code, name_en, name_te, name_hi, about_en, about_te, about_hi, licence_en, licence_te,
                           licence_hi, is_cooled, position) VALUES
    ('COLD', 'Cold storage', 'కోల్డ్ స్టోరేజీ', 'कोल्ड स्टोरेज',
     'Cooled rooms for chilli, potatoes, fruits and seeds', 'మిరప, బంగాళాదుంప, పండ్లు, విత్తనాలకు చల్లని గదులు',
     'मिर्च, आलू, फल और बीज के लिए ठंडे कमरे',
     'Cold storage licence or food safety (FSSAI) licence', 'కోల్డ్ స్టోరేజీ లైసెన్స్ లేదా ఆహార భద్రత (FSSAI) లైసెన్స్',
     'कोल्ड स्टोरेज लाइसेंस या खाद्य सुरक्षा (FSSAI) लाइसेंस', true, 1),
    ('WAREHOUSE', 'Warehouse (godown)', 'గిడ్డంగి (గోడౌన్)', 'गोदाम',
     'Dry rooms for paddy, maize, cotton and pulses', 'వడ్లు, మొక్కజొన్న, పత్తి, పప్పుధాన్యాలకు పొడి గదులు',
     'धान, मक्का, कपास और दालों के लिए सूखे कमरे',
     'Warehouse licence or WDRA registration', 'గిడ్డంగి లైసెన్స్ లేదా WDRA రిజిస్ట్రేషన్',
     'गोदाम लाइसेंस या WDRA पंजीकरण', false, 2),
    ('ONION', 'Ventilated onion storage', 'గాలి తగిలే ఉల్లి నిల్వ', 'हवादार प्याज़ भंडार',
     'Airy sheds for onions, garlic and potatoes', 'ఉల్లి, వెల్లుల్లి, బంగాళాదుంపలకు గాలి తగిలే షెడ్లు',
     'प्याज़, लहसुन और आलू के लिए हवादार शेड',
     'Registration of the shed or a local permit', 'షెడ్ రిజిస్ట్రేషన్ లేదా స్థానిక అనుమతి',
     'शेड का पंजीकरण या स्थानीय अनुमति', false, 3);

COMMIT;
