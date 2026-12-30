-- Services: farmers book drones, borewell rigs and later other services of providers nearby.
--
-- Adds new tables, one sequence and the SERVICE_PROVIDER role. Changes nothing that exists.
-- Run once, after 2027-01-09-pincodes.sql and before starting a backend with the booking module.
--
-- A new service needs only rows in service_types and service_works, see the end of this file. The app shows them by itself.
--
-- Undo with:
--   DROP TABLE service_events, service_ratings, service_bookings, service_days_off, service_slots, service_prices,
--              service_documents, service_offerings, service_providers, service_works, service_types;
--   DROP SEQUENCE service_booking_number_seq;
--   DELETE FROM roles WHERE name = 'SERVICE_PROVIDER';   -- only while no user has the role
BEGIN;

INSERT INTO roles (role_id, name)
SELECT gen_random_uuid(), 'SERVICE_PROVIDER'
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'SERVICE_PROVIDER');

-- What can be booked ---------------------------------------------------------------------------
CREATE TABLE service_types (
    code          varchar(30) PRIMARY KEY,
    name_en       varchar(100) NOT NULL,
    name_te       varchar(100) NOT NULL,
    name_hi       varchar(100) NOT NULL,
    about_en      varchar(200) NOT NULL,
    about_te      varchar(200) NOT NULL,
    about_hi      varchar(200) NOT NULL,
    -- What an admin checks before farmers see a provider
    licence_en    varchar(150) NOT NULL,
    licence_te    varchar(150) NOT NULL,
    licence_hi    varchar(150) NOT NULL,
    default_slots varchar(100) NOT NULL,                -- proposed to new providers, "06:00-09:00,16:00-18:00"
    position      smallint     NOT NULL,
    is_active     boolean      NOT NULL DEFAULT true
);

CREATE TABLE service_works (
    code      varchar(40) PRIMARY KEY,
    type_code varchar(30)  NOT NULL REFERENCES service_types (code),
    name_en   varchar(100) NOT NULL,
    name_te   varchar(100) NOT NULL,
    name_hi   varchar(100) NOT NULL,
    unit      varchar(10)  NOT NULL CHECK (unit IN ('ACRE', 'FOOT', 'HOUR', 'JOB')),
    position  smallint     NOT NULL,
    is_active boolean      NOT NULL DEFAULT true
);
CREATE INDEX idx_service_works_type ON service_works (type_code);

-- Who offers it --------------------------------------------------------------------------------
CREATE TABLE service_providers (
    user_id    uuid PRIMARY KEY REFERENCES users (user_id) ON DELETE CASCADE,
    name       varchar(150) NOT NULL,
    phone      varchar(10)  NOT NULL,
    about      varchar(500),
    pincode    varchar(6)   NOT NULL REFERENCES pincodes (pincode),
    radius_km  smallint     NOT NULL CHECK (radius_km BETWEEN 1 AND 300),
    created_at timestamp(6) NOT NULL,
    updated_at timestamp(6) NOT NULL
);

CREATE TABLE service_offerings (
    id             uuid PRIMARY KEY,
    provider_id    uuid         NOT NULL REFERENCES service_providers (user_id) ON DELETE CASCADE,
    type_code      varchar(30)  NOT NULL REFERENCES service_types (code),
    status         varchar(10)  NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'STOPPED')),
    status_note    varchar(300),
    licence_number varchar(60)  NOT NULL,
    machines       smallint     NOT NULL CHECK (machines BETWEEN 1 AND 50),
    is_open        boolean      NOT NULL DEFAULT true,  -- the provider can pause it
    rating_total   integer      NOT NULL DEFAULT 0,
    rating_count   integer      NOT NULL DEFAULT 0,
    jobs_done      integer      NOT NULL DEFAULT 0,
    submitted_at   timestamp(6) NOT NULL,
    created_at     timestamp(6) NOT NULL,
    updated_at     timestamp(6) NOT NULL,
    UNIQUE (provider_id, type_code)
);
CREATE INDEX idx_service_offerings_search ON service_offerings (type_code, status);

-- Only until an admin has decided
CREATE TABLE service_documents (
    offering_id uuid PRIMARY KEY REFERENCES service_offerings (id) ON DELETE CASCADE,
    image       bytea NOT NULL
);

CREATE TABLE service_prices (
    offering_id  uuid           NOT NULL REFERENCES service_offerings (id) ON DELETE CASCADE,
    work_code    varchar(40)    NOT NULL REFERENCES service_works (code),
    price        numeric(12, 2) NOT NULL CHECK (price > 0),
    min_quantity numeric(10, 2),
    max_quantity numeric(10, 2),                        -- what fits into one booking
    PRIMARY KEY (offering_id, work_code)
);

-- The same times every week
CREATE TABLE service_slots (
    offering_id uuid     NOT NULL REFERENCES service_offerings (id) ON DELETE CASCADE,
    weekday     smallint NOT NULL CHECK (weekday BETWEEN 1 AND 7),  -- 1 is Monday
    start_time  time     NOT NULL,
    end_time    time     NOT NULL CHECK (end_time > start_time),
    PRIMARY KEY (offering_id, weekday, start_time)
);

CREATE TABLE service_days_off (
    provider_id uuid NOT NULL REFERENCES service_providers (user_id) ON DELETE CASCADE,
    day         date NOT NULL,
    PRIMARY KEY (provider_id, day)
);

-- Bookings -------------------------------------------------------------------------------------
CREATE SEQUENCE service_booking_number_seq START 1001;

CREATE TABLE service_bookings (
    id             uuid PRIMARY KEY,
    booking_no     bigint         NOT NULL UNIQUE,
    offering_id    uuid           NOT NULL REFERENCES service_offerings (id),
    work_code      varchar(40)    NOT NULL REFERENCES service_works (code),
    farmer_id      uuid           NOT NULL REFERENCES users (user_id),
    farmer_name    varchar(150)   NOT NULL,
    farmer_phone   varchar(20)    NOT NULL,
    day            date           NOT NULL,
    start_time     time           NOT NULL,
    end_time       time           NOT NULL,
    pincode        varchar(6)     NOT NULL REFERENCES pincodes (pincode),
    place          varchar(300)   NOT NULL,
    note           varchar(500),
    price          numeric(12, 2) NOT NULL,              -- per unit, as it was when booked
    quantity       numeric(10, 2) NOT NULL CHECK (quantity > 0),
    amount         numeric(14, 2) NOT NULL,              -- what it is expected to cost
    final_quantity numeric(10, 2),
    final_amount   numeric(14, 2),
    paid_at        timestamp(6),
    status         varchar(10)    NOT NULL CHECK (status IN ('REQUESTED', 'ACCEPTED', 'STARTED', 'COMPLETED',
                                                             'DECLINED', 'CANCELLED', 'EXPIRED')),
    reason         varchar(30),
    reason_note    varchar(300),
    answer_by      timestamp(6)   NOT NULL,
    created_at     timestamp(6)   NOT NULL,
    updated_at     timestamp(6)   NOT NULL
);
CREATE INDEX idx_service_bookings_farmer ON service_bookings (farmer_id, day DESC);
CREATE INDEX idx_service_bookings_offering ON service_bookings (offering_id, day);
CREATE INDEX idx_service_bookings_open ON service_bookings (status, answer_by) WHERE status IN ('REQUESTED', 'ACCEPTED', 'STARTED');

CREATE TABLE service_ratings (
    booking_id  uuid PRIMARY KEY REFERENCES service_bookings (id) ON DELETE CASCADE,
    offering_id uuid         NOT NULL REFERENCES service_offerings (id) ON DELETE CASCADE,
    farmer_name varchar(150) NOT NULL,
    stars       smallint     NOT NULL CHECK (stars BETWEEN 1 AND 5),
    comment     varchar(500),
    created_at  timestamp(6) NOT NULL
);
CREATE INDEX idx_service_ratings_offering ON service_ratings (offering_id, created_at DESC);

-- The history of a booking, which is also what the other side is told
CREATE TABLE service_events (
    id           uuid PRIMARY KEY,
    type         varchar(20)  NOT NULL,
    booking_id   uuid REFERENCES service_bookings (id) ON DELETE CASCADE,
    offering_id  uuid REFERENCES service_offerings (id) ON DELETE CASCADE,
    recipient_id uuid         NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    person       varchar(150),                           -- who did it
    is_read      boolean      NOT NULL DEFAULT false,
    created_at   timestamp(6) NOT NULL
);
CREATE INDEX idx_service_events_recipient ON service_events (recipient_id, created_at DESC);
CREATE INDEX idx_service_events_booking ON service_events (booking_id);

-- The services ---------------------------------------------------------------------------------
INSERT INTO service_types (code, name_en, name_te, name_hi, about_en, about_te, about_hi,
                           licence_en, licence_te, licence_hi, default_slots, position) VALUES
('DRONE', 'Drone services', 'డ్రోన్ సేవలు', 'ड्रोन सेवाएँ',
 'Spraying, sowing and field survey from the air', 'పిచికారీ, విత్తడం, పొలం సర్వే', 'छिड़काव, बुआई और खेत का सर्वे',
 'Remote pilot certificate', 'రిమోట్ పైలట్ సర్టిఫికేట్', 'रिमोट पायलट प्रमाणपत्र',
 '06:00-08:00,08:00-10:00,16:00-18:00', 1),
('BOREWELL', 'Borewell services', 'బోరుబావి సేవలు', 'बोरवेल सेवाएँ',
 'New borewells, deepening, cleaning and pumps', 'కొత్త బోరు, లోతు పెంచడం, శుభ్రం చేయడం, పంపులు', 'नया बोरवेल, गहराई, सफाई और पंप',
 'Rig registration or business licence', 'రిగ్ రిజిస్ట్రేషన్ లేదా వ్యాపార లైసెన్స్', 'रिग पंजीकरण या व्यवसाय लाइसेंस',
 '06:00-18:00', 2);

INSERT INTO service_works (code, type_code, name_en, name_te, name_hi, unit, position) VALUES
('DRONE_PESTICIDE',    'DRONE', 'Pesticide spraying',      'పురుగుమందు పిచికారీ',     'कीटनाशक छिड़काव',        'ACRE', 1),
('DRONE_FERTILIZER',   'DRONE', 'Liquid fertilizer spraying', 'ద్రవ ఎరువు పిచికారీ',   'तरल खाद का छिड़काव',      'ACRE', 2),
('DRONE_WEEDICIDE',    'DRONE', 'Weed killer spraying',    'కలుపు మందు పిచికారీ',     'खरपतवारनाशक छिड़काव',     'ACRE', 3),
('DRONE_SOWING',       'DRONE', 'Spreading seeds or granules', 'విత్తనాలు, గుళికలు చల్లడం', 'बीज या दानेदार खाद बिखेरना', 'ACRE', 4),
('DRONE_SURVEY',       'DRONE', 'Field survey and photos', 'పొలం సర్వే, ఫోటోలు',        'खेत का सर्वे और फोटो',      'ACRE', 5),
('BOREWELL_POINT',     'BOREWELL', 'Finding water',        'నీటి జాడ గుర్తించడం',        'पानी की खोज',             'JOB',  1),
('BOREWELL_DRILLING',  'BOREWELL', 'New borewell',         'కొత్త బోరు వేయడం',          'नया बोरवेल',              'FOOT', 2),
('BOREWELL_DEEPENING', 'BOREWELL', 'Deepening a borewell', 'బోరు లోతు పెంచడం',         'बोरवेल गहरा करना',         'FOOT', 3),
('BOREWELL_FLUSHING',  'BOREWELL', 'Cleaning a borewell',  'బోరు శుభ్రం చేయడం',         'बोरवेल की सफाई',           'JOB',  4),
('BOREWELL_PUMP',      'BOREWELL', 'Pump fitting or repair', 'పంపు అమర్చడం, మరమ్మతు',   'पंप लगाना या मरम्मत',       'JOB',  5);

COMMIT;
