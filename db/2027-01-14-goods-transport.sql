-- Goods transport: farmers book a vehicle from one place to another, priced by the km with a lowest charge.
--
-- Adds one service with four kinds of vehicle, a new unit for prices (KM), two empty columns to service_prices and five
-- to service_bookings. Changes no existing rows. Can be run again. Needs 2027-01-13-farm-workers.sql. Run before
-- starting a backend whose ServiceBooking has a Trip (ddl-auto is "validate"); an older backend goes on working with it.
--
-- Undo, while nobody offers transport:
--   DELETE FROM service_works WHERE type_code = 'TRANSPORT';
--   DELETE FROM service_types WHERE code = 'TRANSPORT';
--   ALTER TABLE service_bookings DROP COLUMN to_pincode, DROP COLUMN to_place, DROP COLUMN goods,
--       DROP COLUMN load_quintals, DROP COLUMN min_charge;
--   ALTER TABLE service_prices DROP COLUMN min_charge, DROP COLUMN max_load;
BEGIN;

ALTER TABLE service_works DROP CONSTRAINT IF EXISTS service_works_unit_check;
ALTER TABLE service_works ADD CONSTRAINT service_works_unit_check
    CHECK (unit IN ('ACRE', 'FOOT', 'HOUR', 'JOB', 'WORKER_DAY', 'KM'));

-- Only for KM
ALTER TABLE service_prices
    ADD COLUMN IF NOT EXISTS min_charge numeric(12, 2) CHECK (min_charge > 0),             -- for one trip
    ADD COLUMN IF NOT EXISTS max_load   numeric(8, 2) CHECK (max_load > 0);                -- quintals

ALTER TABLE service_bookings
    ADD COLUMN IF NOT EXISTS to_pincode    varchar(6) REFERENCES pincodes (pincode),
    ADD COLUMN IF NOT EXISTS to_place      varchar(300),
    ADD COLUMN IF NOT EXISTS goods         varchar(100),
    ADD COLUMN IF NOT EXISTS load_quintals numeric(8, 2),
    ADD COLUMN IF NOT EXISTS min_charge    numeric(12, 2);                                -- as it was when booked

INSERT INTO service_types (code, name_en, name_te, name_hi, about_en, about_te, about_hi,
                           licence_en, licence_te, licence_hi, default_slots, position) VALUES
('TRANSPORT', 'Goods transport', 'సరుకు రవాణా', 'माल ढुलाई',
 'Autos, mini trucks and lorries for your crops', 'మీ పంటలకు ఆటోలు, మినీ ట్రక్కులు, లారీలు', 'आपकी फसल के लिए ऑटो, मिनी ट्रक और लॉरी',
 'Registration certificate (RC) of the vehicle', 'వాహనం రిజిస్ట్రేషన్ సర్టిఫికేట్ (ఆర్‌సీ)', 'वाहन का पंजीकरण प्रमाणपत्र (आरसी)',
 '06:00-12:00,12:00-18:00', 10)
ON CONFLICT (code) DO NOTHING;

INSERT INTO service_works (code, type_code, name_en, name_te, name_hi, unit, position) VALUES
('TRANSPORT_AUTO',  'TRANSPORT', 'Goods auto',   'గూడ్స్ ఆటో',      'माल ऑटो',      'KM', 1),
('TRANSPORT_MINI',  'TRANSPORT', 'Mini truck',   'మినీ ట్రక్కు',     'मिनी ट्रक',     'KM', 2),
('TRANSPORT_TRUCK', 'TRANSPORT', 'Medium truck', 'మధ్యస్థ ట్రక్కు',  'मध्यम ट्रक',    'KM', 3),
('TRANSPORT_LORRY', 'TRANSPORT', 'Lorry',        'లారీ',            'लॉरी',         'KM', 4)
ON CONFLICT (code) DO NOTHING;

COMMIT;
