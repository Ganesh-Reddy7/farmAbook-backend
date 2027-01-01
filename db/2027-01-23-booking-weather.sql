-- Tells both sides of a booking when the weather turns bad for it.
--
-- Adds the table booking_weather (the worst weather already known for a booking, so that nobody is told twice) and the
-- column service_events.detail (which weather a notice is about). Existing rows stay as they are. Needs
-- 2027-01-22-work-weather.sql. Run once, before starting a backend with these notices (ddl-auto is "validate"); an older
-- backend goes on working with it, but not once there are notices of the type WEATHER.
--
-- Undo:
--   DELETE FROM service_events WHERE type = 'WEATHER';
--   ALTER TABLE service_events DROP COLUMN detail;
--   DROP TABLE booking_weather;
BEGIN;

ALTER TABLE service_events ADD COLUMN detail varchar(20);

CREATE TABLE booking_weather (
    booking_id uuid PRIMARY KEY REFERENCES service_bookings (id) ON DELETE CASCADE,
    -- The time it was checked for; after a change of the time it is checked anew
    day        date NOT NULL,
    start_time time NOT NULL,
    worst      varchar(20)  -- null while the weather is good
);

COMMIT;
