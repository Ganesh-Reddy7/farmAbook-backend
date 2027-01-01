-- Crop Trends: what is sown in a village, mandal, district, state and India.
--
-- Farmers' own crops are counted from the tables that exist; they only get indexes, as they are now also read by place.
-- government_crop_areas is for the official area of each crop and district. It stays empty until we may use such
-- figures; until then the app says that there are none yet. State and India are the sums of the districts.
-- Nothing that exists is changed. Run once. An older backend goes on working with it.
--
-- Undo:
--   DROP TABLE government_crop_areas;
--   DROP INDEX idx_parcels_village, idx_parcels_sub_district, idx_parcels_district, idx_parcels_state,
--              idx_parcel_crop_cycles_year;
BEGIN;

CREATE TABLE government_crop_areas (
    district_id uuid           NOT NULL REFERENCES districts (id),
    crop_id     uuid           NOT NULL REFERENCES crops (id),
    -- The year it begins in, as everywhere: 2026 for 2026-27
    year        integer        NOT NULL,
    season      varchar(20)    NOT NULL CHECK (season IN ('KHARIF', 'RABI', 'SUMMER', 'YEARLY')),
    acres       numeric(14, 2) NOT NULL CHECK (acres > 0),
    PRIMARY KEY (year, district_id, season, crop_id)
);

CREATE INDEX idx_parcels_village ON parcels (village_id) WHERE is_active;
CREATE INDEX idx_parcels_sub_district ON parcels (sub_district_id) WHERE is_active;
CREATE INDEX idx_parcels_district ON parcels (district_id) WHERE is_active;
CREATE INDEX idx_parcels_state ON parcels (state_id) WHERE is_active;
CREATE INDEX idx_parcel_crop_cycles_year ON parcel_crop_cycles (year) WHERE is_active;

COMMIT;
