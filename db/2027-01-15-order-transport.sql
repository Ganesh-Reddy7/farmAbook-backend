-- Transport of an E-Market order: a farmer books a vehicle for the own part of an order.
--
-- Adds one empty column to market_order_items and changes no rows. Can be run again. Needs
-- 2027-01-14-goods-transport.sql. Run before starting a backend whose MarketOrderItem has a transport (ddl-auto is
-- "validate"); an older backend goes on working with it.
--
-- Undo: ALTER TABLE market_order_items DROP COLUMN transport_booking_id;
BEGIN;

-- The latest booking, also when it was declined or cancelled
ALTER TABLE market_order_items
    ADD COLUMN IF NOT EXISTS transport_booking_id uuid REFERENCES service_bookings (id);
CREATE INDEX IF NOT EXISTS idx_market_order_items_transport ON market_order_items (transport_booking_id);

COMMIT;
