-- Weather advice for bookings of services: which rule of the weather each work follows.
--
-- Adds one column to service_works and fills it for the works that exist. Nothing else changes. Without a rule a work
-- has no advice. Needs 2027-01-14-goods-transport.sql. Run once, before starting a backend with the advice (ddl-auto is
-- "validate"); an older backend goes on working with it.
--
-- Undo:
--   ALTER TABLE service_works DROP COLUMN weather_rule;
BEGIN;

ALTER TABLE service_works ADD COLUMN weather_rule varchar(20)
    CONSTRAINT service_works_weather_rule_check CHECK (weather_rule IN
        ('SPRAYING', 'FLYING', 'HARVEST', 'SOIL', 'PLANTING', 'MACHINE', 'GOODS', 'OUTDOOR'));

UPDATE service_works SET weather_rule = CASE
    WHEN code IN ('DRONE_PESTICIDE', 'DRONE_WEEDICIDE', 'DRONE_FERTILIZER', 'WORKERS_SPRAYING') THEN 'SPRAYING'
    WHEN type_code = 'DRONE' THEN 'FLYING'
    WHEN code IN ('BALER_TRANSPORT', 'TRACTOR_TRAILER', 'WORKERS_LOADING') OR type_code = 'TRANSPORT' THEN 'GOODS'
    WHEN code IN ('TRACTOR_HARVESTER', 'WORKERS_HARVEST', 'WORKERS_COTTON', 'WORKERS_CHILLI')
        OR type_code IN ('HARVESTER', 'BALER') THEN 'HARVEST'
    WHEN code = 'WORKERS_TRANSPLANTING' OR type_code = 'TRANSPLANTER' THEN 'PLANTING'
    WHEN type_code IN ('TRACTOR', 'JCB') THEN 'SOIL'
    WHEN type_code IN ('BOREWELL', 'MOTOR_REPAIR') THEN 'MACHINE'
    WHEN type_code = 'WORKERS' THEN 'OUTDOOR'
END;

COMMIT;
