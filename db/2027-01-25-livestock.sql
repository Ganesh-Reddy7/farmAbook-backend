-- Livestock: people sell cows, buffaloes, oxen, goats, sheep, hens and more, or say what they want to buy.
--
-- Adds eight new tables and changes no others. Needs 2027-01-09-pincodes.sql. Run once, before starting a backend with
-- the livestock module (ddl-auto is "validate"); an older backend goes on working with it.
--
-- Undo, which deletes everything that was listed:
--   DROP TABLE livestock_reports, livestock_events, livestock_requests, livestock_wanted, livestock_photos,
--              livestock_animals, livestock_breeds, livestock_kinds;
--   DROP SEQUENCE livestock_request_number_seq;
BEGIN;

-- What can be sold. A new kind or breed is only a new row. The flags say what the form asks for.
CREATE TABLE livestock_kinds (
    code         varchar(30) PRIMARY KEY,
    name_en      varchar(100) NOT NULL,                  -- one animal: "Cow"
    name_te      varchar(100) NOT NULL,
    name_hi      varchar(100) NOT NULL,
    fixed_sex    varchar(6) CHECK (fixed_sex IN ('FEMALE', 'MALE')),  -- a cow is always female
    gives_milk   boolean      NOT NULL DEFAULT false,
    does_work    boolean      NOT NULL DEFAULT false,    -- ploughing and carts
    is_poultry   boolean      NOT NULL DEFAULT false,
    has_tag      boolean      NOT NULL DEFAULT false,    -- official ear tag with 12 digits
    rearing_only boolean      NOT NULL DEFAULT false,    -- only for farming, dairy and rearing, the app says so
    position     smallint     NOT NULL,
    is_active    boolean      NOT NULL DEFAULT true
);

CREATE TABLE livestock_breeds (
    code      varchar(40) PRIMARY KEY,
    kind_code varchar(30)  NOT NULL REFERENCES livestock_kinds (code),
    name_en   varchar(100) NOT NULL,
    name_te   varchar(100) NOT NULL,
    name_hi   varchar(100) NOT NULL,
    position  smallint     NOT NULL,
    is_active boolean      NOT NULL DEFAULT true
);
CREATE INDEX idx_livestock_breeds_kind ON livestock_breeds (kind_code, position);

-- One animal, or a group that is alike. All details are what the seller says.
CREATE TABLE livestock_animals (
    id            uuid PRIMARY KEY,
    owner_id      uuid           NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    owner_name    varchar(150)   NOT NULL,
    kind_code     varchar(30)    NOT NULL REFERENCES livestock_kinds (code),
    breed_code    varchar(40) REFERENCES livestock_breeds (code),        -- null when not known
    sex           varchar(6)     NOT NULL CHECK (sex IN ('FEMALE', 'MALE', 'MIXED')),
    age_months    smallint       NOT NULL CHECK (age_months BETWEEN 0 AND 360),
    quantity      integer        NOT NULL CHECK (quantity BETWEEN 0 AND 10000),  -- still there, sold ones are gone
    price         numeric(12, 2) NOT NULL CHECK (price > 0),
    price_for     varchar(4)     NOT NULL CHECK (price_for IN ('EACH', 'ALL')),  -- a pair is two animals for ALL
    is_negotiable boolean        NOT NULL DEFAULT false,
    milk_litres   numeric(4, 1) CHECK (milk_litres > 0),                 -- a day
    calvings      smallint CHECK (calvings BETWEEN 0 AND 20),
    is_pregnant   boolean        NOT NULL DEFAULT false,
    has_calf      boolean        NOT NULL DEFAULT false,                 -- is sold with its young one
    is_trained    boolean        NOT NULL DEFAULT false,                 -- for ploughing or carts
    weight_kg     numeric(6, 1) CHECK (weight_kg > 0),
    raised_for    varchar(4) CHECK (raised_for IN ('EGGS', 'MEAT', 'BOTH')),  -- poultry
    is_vaccinated boolean,                                               -- null when not known
    vaccinated_on date,
    health_note   varchar(300),                                          -- known illness or injury
    ear_tag       varchar(12),                                           -- only shown after the seller agreed
    description   varchar(1000),
    pincode       varchar(6)     NOT NULL REFERENCES pincodes (pincode),
    place         varchar(300)   NOT NULL,                               -- only shown after the seller agreed
    status        varchar(10)    NOT NULL CHECK (status IN ('ACTIVE', 'PAUSED', 'EXPIRED', 'CLOSED', 'REMOVED')),
    status_note   varchar(300),                                          -- why an admin removed it
    expires_on    date           NOT NULL,                               -- the last day it is shown
    is_end_told   boolean        NOT NULL DEFAULT false,                 -- the owner knows that it ends soon
    created_at    timestamp(6)   NOT NULL,
    updated_at    timestamp(6)   NOT NULL
);
CREATE INDEX idx_livestock_animals_owner ON livestock_animals (owner_id, created_at DESC);
CREATE INDEX idx_livestock_animals_search ON livestock_animals (status, kind_code);

CREATE TABLE livestock_photos (
    id         uuid PRIMARY KEY,
    animal_id  uuid         NOT NULL REFERENCES livestock_animals (id) ON DELETE CASCADE,
    image      bytea        NOT NULL,
    created_at timestamp(6) NOT NULL
);
CREATE INDEX idx_livestock_photos_animal ON livestock_photos (animal_id, created_at);

-- What somebody wants to buy. Null means that it does not matter.
CREATE TABLE livestock_wanted (
    id          uuid PRIMARY KEY,
    owner_id    uuid         NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    owner_name  varchar(150) NOT NULL,
    kind_code   varchar(30)  NOT NULL REFERENCES livestock_kinds (code),
    breed_code  varchar(40) REFERENCES livestock_breeds (code),
    sex         varchar(6) CHECK (sex IN ('FEMALE', 'MALE')),
    quantity    integer      NOT NULL CHECK (quantity BETWEEN 1 AND 10000),
    max_price   numeric(12, 2) CHECK (max_price > 0),                    -- for one animal
    min_milk    numeric(4, 1) CHECK (min_milk > 0),
    radius_km   smallint     NOT NULL CHECK (radius_km BETWEEN 5 AND 500),
    note        varchar(500),
    pincode     varchar(6)   NOT NULL REFERENCES pincodes (pincode),
    status      varchar(10)  NOT NULL CHECK (status IN ('ACTIVE', 'PAUSED', 'EXPIRED', 'CLOSED', 'REMOVED')),
    status_note varchar(300),
    expires_on  date         NOT NULL,
    is_end_told boolean      NOT NULL DEFAULT false,
    created_at  timestamp(6) NOT NULL,
    updated_at  timestamp(6) NOT NULL
);
CREATE INDEX idx_livestock_wanted_owner ON livestock_wanted (owner_id, created_at DESC);
CREATE INDEX idx_livestock_wanted_search ON livestock_wanted (status, kind_code);

-- A buyer asks for an animal, or a seller offers one to somebody who wants such an animal. The other one answers.
CREATE SEQUENCE livestock_request_number_seq START 1001;

CREATE TABLE livestock_requests (
    id           uuid PRIMARY KEY,
    request_no   bigint         NOT NULL UNIQUE,
    animal_id    uuid           NOT NULL REFERENCES livestock_animals (id) ON DELETE CASCADE,
    wanted_id    uuid REFERENCES livestock_wanted (id) ON DELETE SET NULL,
    by_seller    boolean        NOT NULL,
    buyer_id     uuid           NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    buyer_name   varchar(150)   NOT NULL,
    buyer_phone  varchar(20)    NOT NULL,
    seller_phone varchar(20)    NOT NULL,
    quantity     integer        NOT NULL CHECK (quantity > 0),
    amount       numeric(14, 2) NOT NULL,                  -- offered for all of them
    final_amount numeric(14, 2),
    note         varchar(500),
    status       varchar(9)     NOT NULL CHECK (status IN ('REQUESTED', 'ACCEPTED', 'SOLD', 'DECLINED', 'CANCELLED',
                                                           'EXPIRED')),
    reason_note  varchar(300),
    answer_by    timestamp(6)   NOT NULL,
    accepted_at  timestamp(6),
    created_at   timestamp(6)   NOT NULL,
    updated_at   timestamp(6)   NOT NULL
);
CREATE INDEX idx_livestock_requests_animal ON livestock_requests (animal_id, status);
CREATE INDEX idx_livestock_requests_buyer ON livestock_requests (buyer_id, created_at DESC);
-- Nobody has two open requests for the same animal
CREATE UNIQUE INDEX uq_livestock_requests_open ON livestock_requests (animal_id, buyer_id)
    WHERE status IN ('REQUESTED', 'ACCEPTED');

-- The history of a request and the notices in one. Without a request it is about the own animal or search.
CREATE TABLE livestock_events (
    id           uuid PRIMARY KEY,
    type         varchar(20)  NOT NULL,
    request_id   uuid REFERENCES livestock_requests (id) ON DELETE CASCADE,
    animal_id    uuid REFERENCES livestock_animals (id) ON DELETE CASCADE,
    wanted_id    uuid REFERENCES livestock_wanted (id) ON DELETE CASCADE,
    recipient_id uuid         NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    person       varchar(150),
    is_read      boolean      NOT NULL DEFAULT false,
    created_at   timestamp(6) NOT NULL,
    CHECK (animal_id IS NOT NULL OR wanted_id IS NOT NULL)
);
CREATE INDEX idx_livestock_events_recipient ON livestock_events (recipient_id, created_at DESC);
CREATE INDEX idx_livestock_events_request ON livestock_events (request_id);

CREATE TABLE livestock_reports (
    id          uuid PRIMARY KEY,
    animal_id   uuid REFERENCES livestock_animals (id) ON DELETE CASCADE,
    wanted_id   uuid REFERENCES livestock_wanted (id) ON DELETE CASCADE,
    reporter_id uuid         NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    reason      varchar(15)  NOT NULL CHECK (reason IN ('FAKE', 'STOLEN', 'SICK', 'FORBIDDEN', 'WRONG_DETAILS', 'OTHER')),
    note        varchar(300),
    is_handled  boolean      NOT NULL DEFAULT false,
    created_at  timestamp(6) NOT NULL,
    CHECK ((animal_id IS NULL) <> (wanted_id IS NULL)),
    UNIQUE (animal_id, reporter_id),
    UNIQUE (wanted_id, reporter_id)
);

INSERT INTO livestock_kinds (code, name_en, name_te, name_hi, fixed_sex, gives_milk, does_work, is_poultry, has_tag,
                             rearing_only, position) VALUES
    ('COW', 'Cow', 'ఆవు', 'गाय', 'FEMALE', true, false, false, true, true, 1),
    ('BUFFALO', 'Buffalo', 'గేదె', 'भैंस', NULL, true, true, false, true, true, 2),
    ('OX', 'Ox or bull', 'ఎద్దు', 'बैल', 'MALE', false, true, false, true, true, 3),
    ('GOAT', 'Goat', 'మేక', 'बकरी', NULL, true, false, false, true, false, 4),
    ('SHEEP', 'Sheep', 'గొర్రె', 'भेड़', NULL, false, false, false, true, false, 5),
    ('HEN', 'Hen', 'కోడి', 'मुर्गी', NULL, false, false, true, false, false, 6),
    ('DUCK', 'Duck', 'బాతు', 'बत्तख', NULL, false, false, true, false, false, 7),
    ('PIG', 'Pig', 'పంది', 'सूअर', NULL, false, false, false, false, false, 8);

INSERT INTO livestock_breeds (code, kind_code, name_en, name_te, name_hi, position) VALUES
    ('COW_LOCAL', 'COW', 'Local', 'నాటు', 'देसी', 1),
    ('COW_ONGOLE', 'COW', 'Ongole', 'ఒంగోలు', 'ओंगोल', 2),
    ('COW_GIR', 'COW', 'Gir', 'గిర్', 'गिर', 3),
    ('COW_SAHIWAL', 'COW', 'Sahiwal', 'సాహివాల్', 'साहीवाल', 4),
    ('COW_RED_SINDHI', 'COW', 'Red Sindhi', 'రెడ్ సింధీ', 'लाल सिंधी', 5),
    ('COW_THARPARKAR', 'COW', 'Tharparkar', 'థార్‌పార్కర్', 'थारपारकर', 6),
    ('COW_PUNGANUR', 'COW', 'Punganur', 'పుంగనూరు', 'पुंगनूर', 7),
    ('COW_JERSEY', 'COW', 'Jersey or Jersey cross', 'జెర్సీ, జెర్సీ సంకర', 'जर्सी या जर्सी संकर', 8),
    ('COW_HF', 'COW', 'Holstein (HF) or HF cross', 'హెచ్‌ఎఫ్, హెచ్‌ఎఫ్ సంకర', 'एचएफ या एचएफ संकर', 9),
    ('BUFFALO_LOCAL', 'BUFFALO', 'Local', 'నాటు', 'देसी', 1),
    ('BUFFALO_MURRAH', 'BUFFALO', 'Murrah', 'ముర్రా', 'मुर्रा', 2),
    ('BUFFALO_GRADED_MURRAH', 'BUFFALO', 'Graded Murrah', 'గ్రేడెడ్ ముర్రా', 'ग्रेडेड मुर्रा', 3),
    ('BUFFALO_JAFFARABADI', 'BUFFALO', 'Jaffarabadi', 'జాఫరాబాదీ', 'जाफराबादी', 4),
    ('BUFFALO_MEHSANA', 'BUFFALO', 'Mehsana', 'మెహసానా', 'मेहसाना', 5),
    ('BUFFALO_SURTI', 'BUFFALO', 'Surti', 'సూర్తి', 'सुरती', 6),
    ('BUFFALO_NILI_RAVI', 'BUFFALO', 'Nili-Ravi', 'నీలి-రావి', 'नीली-रावी', 7),
    ('OX_LOCAL', 'OX', 'Local', 'నాటు', 'देसी', 1),
    ('OX_ONGOLE', 'OX', 'Ongole', 'ఒంగోలు', 'ओंगोल', 2),
    ('OX_HALLIKAR', 'OX', 'Hallikar', 'హల్లికార్', 'हल्लीकर', 3),
    ('OX_AMRITMAHAL', 'OX', 'Amritmahal', 'అమృత్‌మహల్', 'अमृतमहल', 4),
    ('OX_KANGAYAM', 'OX', 'Kangayam', 'కంగాయం', 'कांगायम', 5),
    ('OX_KHILLARI', 'OX', 'Khillari', 'ఖిల్లారి', 'खिल्लारी', 6),
    ('OX_NAGORI', 'OX', 'Nagori', 'నాగోరి', 'नागौरी', 7),
    ('GOAT_LOCAL', 'GOAT', 'Local', 'నాటు', 'देसी', 1),
    ('GOAT_OSMANABADI', 'GOAT', 'Osmanabadi', 'ఉస్మానాబాదీ', 'उस्मानाबादी', 2),
    ('GOAT_JAMUNAPARI', 'GOAT', 'Jamunapari', 'జమునాపారి', 'जमुनापारी', 3),
    ('GOAT_BEETAL', 'GOAT', 'Beetal', 'బీటల్', 'बीटल', 4),
    ('GOAT_SIROHI', 'GOAT', 'Sirohi', 'సిరోహి', 'सिरोही', 5),
    ('GOAT_BARBARI', 'GOAT', 'Barbari', 'బార్బరి', 'बरबरी', 6),
    ('GOAT_BLACK_BENGAL', 'GOAT', 'Black Bengal', 'బ్లాక్ బెంగాల్', 'ब्लैक बंगाल', 7),
    ('GOAT_BOER', 'GOAT', 'Boer or Boer cross', 'బోయర్, బోయర్ సంకర', 'बोअर या बोअर संकर', 8),
    ('SHEEP_LOCAL', 'SHEEP', 'Local', 'నాటు', 'देसी', 1),
    ('SHEEP_NELLORE', 'SHEEP', 'Nellore', 'నెల్లూరు', 'नेल्लोर', 2),
    ('SHEEP_DECCANI', 'SHEEP', 'Deccani', 'దక్కనీ', 'दक्कनी', 3),
    ('SHEEP_MACHERLA', 'SHEEP', 'Macherla', 'మాచర్ల', 'माचेरला', 4),
    ('SHEEP_MANDYA', 'SHEEP', 'Mandya', 'మాండ్య', 'मांड्या', 5),
    ('SHEEP_MARWARI', 'SHEEP', 'Marwari', 'మార్వాడీ', 'मारवाड़ी', 6),
    ('HEN_COUNTRY', 'HEN', 'Country', 'నాటు', 'देसी', 1),
    ('HEN_ASEEL', 'HEN', 'Aseel', 'అసీల్', 'असील', 2),
    ('HEN_KADAKNATH', 'HEN', 'Kadaknath', 'కడక్‌నాథ్', 'कड़कनाथ', 3),
    ('HEN_VANARAJA', 'HEN', 'Vanaraja', 'వనరాజా', 'वनराजा', 4),
    ('HEN_GIRIRAJA', 'HEN', 'Giriraja', 'గిరిరాజా', 'गिरिराजा', 5),
    ('HEN_LAYER', 'HEN', 'Layer', 'లేయర్', 'लेयर', 6),
    ('HEN_BROILER', 'HEN', 'Broiler', 'బ్రాయిలర్', 'ब्रॉयलर', 7),
    ('DUCK_LOCAL', 'DUCK', 'Local', 'నాటు', 'देसी', 1),
    ('DUCK_KHAKI_CAMPBELL', 'DUCK', 'Khaki Campbell', 'ఖాకీ క్యాంప్‌బెల్', 'खाकी कैंपबेल', 2),
    ('DUCK_INDIAN_RUNNER', 'DUCK', 'Indian Runner', 'ఇండియన్ రన్నర్', 'इंडियन रनर', 3),
    ('PIG_LOCAL', 'PIG', 'Local', 'నాటు', 'देसी', 1),
    ('PIG_YORKSHIRE', 'PIG', 'Large White Yorkshire', 'లార్జ్ వైట్ యార్క్‌షైర్', 'लार्ज व्हाइट यॉर्कशायर', 2),
    ('PIG_LANDRACE', 'PIG', 'Landrace', 'ల్యాండ్రేస్', 'लैंडरेस', 3);

COMMIT;
