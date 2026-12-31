-- Investments from booked services: a farmer adds the cost of a finished booking to a crop.
--
-- Adds one empty column to investment and changes no rows. Can be run again. Needs 2027-01-10-services.sql.
-- Run before starting a backend whose Investment has a bookingId (ddl-auto is "validate"); an older backend goes on
-- working with it.
--
-- Undo: ALTER TABLE investment DROP COLUMN booking_id;
BEGIN;

ALTER TABLE investment
    ADD COLUMN IF NOT EXISTS booking_id uuid REFERENCES service_bookings (id) ON DELETE SET NULL;

-- A booking counts once. A removed investment does not count, so the booking can be added again.
CREATE UNIQUE INDEX IF NOT EXISTS uk_investment_booking ON investment (booking_id) WHERE is_active;

COMMIT;
