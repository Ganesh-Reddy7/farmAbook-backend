-- One cost split over several crops: the parts of a booked service are one investment per crop.
--
-- Replaces the index that allowed one investment per booking by one that allows one per booking and crop. Changes no
-- rows. Can be run again. Needs 2027-01-16-booked-investment.sql. An older backend goes on working with it.
--
-- Undo, while no booking is split:
--   DROP INDEX uk_investment_booking_crop;
--   CREATE UNIQUE INDEX uk_investment_booking ON investment (booking_id) WHERE is_active;
BEGIN;

CREATE UNIQUE INDEX IF NOT EXISTS uk_investment_booking_crop ON investment (booking_id, cycle_id) WHERE is_active;
DROP INDEX IF EXISTS uk_investment_booking;

COMMIT;
