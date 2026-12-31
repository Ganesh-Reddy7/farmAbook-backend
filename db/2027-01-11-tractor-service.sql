-- Tractor work as a service: farmers book tractors nearby, and accepted bookings become jobs of the Tractor module.
--
-- Adds rows for one service and its works, and one empty column to tractor_schedule and tractor_activity. Changes no
-- existing rows. Can be run again. Needs 2027-01-10-services.sql. Run before starting a backend whose TractorSchedule
-- has a bookingId (ddl-auto is "validate").
--
-- The code of a work is TRACTOR_ and an EquipmentType, so that the job gets the right equipment.
--
-- Undo, while nobody offers tractor work:
--   ALTER TABLE tractor_schedule DROP COLUMN booking_id;
--   ALTER TABLE tractor_activity DROP COLUMN booking_id;
--   DELETE FROM service_works WHERE type_code = 'TRACTOR';
--   DELETE FROM service_types WHERE code = 'TRACTOR';
BEGIN;

INSERT INTO service_types (code, name_en, name_te, name_hi, about_en, about_te, about_hi,
                           licence_en, licence_te, licence_hi, default_slots, position) VALUES
('TRACTOR', 'Tractor services', 'ట్రాక్టర్ సేవలు', 'ट्रैक्टर सेवाएँ',
 'Ploughing, sowing, harvesting and transport', 'దుక్కి, విత్తడం, కోత, రవాణా', 'जुताई, बुआई, कटाई और ढुलाई',
 'Registration certificate (RC)', 'రిజిస్ట్రేషన్ సర్టిఫికేట్ (ఆర్‌సీ)', 'पंजीकरण प्रमाणपत्र (आरसी)',
 '06:00-10:00,10:00-14:00,14:00-18:00', 3)
ON CONFLICT (code) DO NOTHING;

INSERT INTO service_works (code, type_code, name_en, name_te, name_hi, unit, position) VALUES
('TRACTOR_PLOUGH',     'TRACTOR', 'Ploughing',             'నాగలితో దుక్కి',          'हल से जुताई',            'ACRE', 1),
('TRACTOR_CULTIVATOR', 'TRACTOR', 'Cultivator work',       'కల్టివేటర్ పని',          'कल्टीवेटर से जुताई',      'ACRE', 2),
('TRACTOR_ROTAVATOR',  'TRACTOR', 'Rotavator work',        'రోటావేటర్ పని',          'रोटावेटर से जुताई',       'ACRE', 3),
('TRACTOR_SEED_DRILL', 'TRACTOR', 'Sowing with a seed drill', 'విత్తన గొర్రుతో విత్తడం', 'सीड ड्रिल से बुआई',      'ACRE', 4),
('TRACTOR_HARVESTER',  'TRACTOR', 'Harvesting',            'హార్వెస్టర్‌తో కోత',        'हार्वेस्टर से कटाई',       'HOUR', 5),
('TRACTOR_LEVELLER',   'TRACTOR', 'Levelling land',        'భూమి చదును చేయడం',      'ज़मीन समतल करना',        'HOUR', 6),
('TRACTOR_TRAILER',    'TRACTOR', 'Transport with a trailer', 'ట్రైలర్‌తో రవాణా',      'ट्रेलर से ढुलाई',          'HOUR', 7)
ON CONFLICT (code) DO NOTHING;

-- The booking a job or a return comes from
ALTER TABLE tractor_schedule
    ADD COLUMN IF NOT EXISTS booking_id uuid UNIQUE REFERENCES service_bookings (id) ON DELETE SET NULL;
ALTER TABLE tractor_activity
    ADD COLUMN IF NOT EXISTS booking_id uuid UNIQUE REFERENCES service_bookings (id) ON DELETE SET NULL;

COMMIT;
