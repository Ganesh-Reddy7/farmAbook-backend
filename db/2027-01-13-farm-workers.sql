-- Farm workers in groups: a group leader offers workers, and farmers book some of them for one to seven days in a row.
--
-- Adds one service with its works, a new unit for prices (per worker and day), and three columns to service_bookings.
-- Existing bookings get days = 1 and no workers, which is what they are. Can be run again until 2027-01-14-goods-transport.sql is applied. Needs 2027-01-10-services.sql.
-- Run before starting a backend whose ServiceBooking has workers (ddl-auto is "validate"); an older backend goes on
-- working with it.
--
-- Undo, while nobody offers workers:
--   DELETE FROM service_works WHERE type_code = 'WORKERS';
--   DELETE FROM service_types WHERE code = 'WORKERS';
--   DROP INDEX idx_service_bookings_period;
--   ALTER TABLE service_bookings DROP COLUMN last_day, DROP COLUMN days, DROP COLUMN workers;
BEGIN;

ALTER TABLE service_works DROP CONSTRAINT IF EXISTS service_works_unit_check;
ALTER TABLE service_works ADD CONSTRAINT service_works_unit_check
    CHECK (unit IN ('ACRE', 'FOOT', 'HOUR', 'JOB', 'WORKER_DAY'));

-- "machines" is the number of workers of a group
ALTER TABLE service_offerings DROP CONSTRAINT IF EXISTS service_offerings_machines_check;
ALTER TABLE service_offerings ADD CONSTRAINT service_offerings_machines_check CHECK (machines BETWEEN 1 AND 100);

ALTER TABLE service_bookings
    ADD COLUMN IF NOT EXISTS workers smallint CHECK (workers BETWEEN 1 AND 100),          -- only for WORKER_DAY
    ADD COLUMN IF NOT EXISTS days    smallint NOT NULL DEFAULT 1 CHECK (days BETWEEN 1 AND 7);
ALTER TABLE service_bookings
    ADD COLUMN IF NOT EXISTS last_day date GENERATED ALWAYS AS (day + (days - 1)) STORED;
CREATE INDEX IF NOT EXISTS idx_service_bookings_period ON service_bookings (offering_id, last_day);

INSERT INTO service_types (code, name_en, name_te, name_hi, about_en, about_te, about_hi,
                           licence_en, licence_te, licence_hi, default_slots, position) VALUES
('WORKERS', 'Farm workers', 'వ్యవసాయ కూలీలు', 'खेत मज़दूर',
 'Groups for weeding, picking, harvesting and more', 'కలుపు, కోత, ఏరడం మొదలైన పనులకు బృందాలు', 'निराई, तुड़ाई, कटाई आदि के लिए समूह',
 'e-Shram card or another ID of the group leader', 'బృంద నాయకుని ఈ-శ్రమ్ కార్డు లేదా మరో గుర్తింపు కార్డు', 'समूह के मुखिया का ई-श्रम कार्ड या अन्य पहचान पत्र',
 '08:00-17:00', 9)
ON CONFLICT (code) DO NOTHING;

INSERT INTO service_works (code, type_code, name_en, name_te, name_hi, unit, position) VALUES
('WORKERS_SOWING',        'WORKERS', 'Sowing by hand',            'చేతితో విత్తనాలు వేయడం',   'हाथ से बुआई',            'WORKER_DAY', 1),
('WORKERS_TRANSPLANTING', 'WORKERS', 'Transplanting by hand',     'చేతితో నాట్లు వేయడం',      'हाथ से रोपाई',           'WORKER_DAY', 2),
('WORKERS_WEEDING',       'WORKERS', 'Weeding',                   'కలుపు తీయడం',              'निराई',                  'WORKER_DAY', 3),
('WORKERS_SPRAYING',      'WORKERS', 'Spraying with a hand pump', 'చేతి పంపుతో పిచికారీ',     'हाथ के पंप से छिड़काव',   'WORKER_DAY', 4),
('WORKERS_COTTON',        'WORKERS', 'Picking cotton',            'పత్తి ఏరడం',               'कपास चुनना',             'WORKER_DAY', 5),
('WORKERS_CHILLI',        'WORKERS', 'Picking chilli',            'మిరపకాయలు కోయడం',         'मिर्च तोड़ना',            'WORKER_DAY', 6),
('WORKERS_HARVEST',       'WORKERS', 'Harvesting by hand',        'చేతితో కోత',               'हाथ से कटाई',            'WORKER_DAY', 7),
('WORKERS_LOADING',       'WORKERS', 'Loading and unloading',     'ఎగుమతి, దిగుమతి పని',      'लादना और उतारना',        'WORKER_DAY', 8),
('WORKERS_GENERAL',       'WORKERS', 'Other farm work',           'ఇతర పొలం పనులు',           'खेत के अन्य काम',        'WORKER_DAY', 9)
ON CONFLICT (code) DO NOTHING;

COMMIT;
