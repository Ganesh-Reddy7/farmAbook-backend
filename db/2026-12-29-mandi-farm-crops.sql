-- Mandi: which prices belong to a crop a farmer has sown, for "My crops" in the Mandi tab.
--
-- mandi_commodities.crop_id is one crop, and only when the price is right for a listing in the E-Market. A farmer who
-- has sown peas or chilli also wants to see the prices of green peas and dry chillies, and our list has several crops
-- for cotton, peas, rice and wheat. Crops with the same name as crop_id are found without a row here.
--
-- Adds one table. Changes no prices. Can be run again. Undo with: DROP TABLE mandi_farm_crops;
-- Run before starting a backend that has the MandiCommodity.farmCrops field.
BEGIN;

CREATE TABLE IF NOT EXISTS mandi_farm_crops (
    commodity_id uuid NOT NULL REFERENCES mandi_commodities (id) ON DELETE CASCADE,
    crop_id      uuid NOT NULL REFERENCES crops (id),
    PRIMARY KEY (commodity_id, crop_id)
);

CREATE TEMP TABLE farm_crop_names (name varchar(150), crop_code varchar(20)) ON COMMIT DROP;
INSERT INTO farm_crop_names VALUES
    ('Cotton', '900100'),
    ('Green Peas', '200600'),
    ('Peas Wet', '200600'),
    ('Pea Pod/Pea Cod/हरी मटर', '200600'),
    ('Field Pea', '200600'),
    ('Peas(Dry)', '200600'),
    ('Green Peas', '200601'),
    ('Peas Wet', '200601'),
    ('Pea Pod/Pea Cod/हरी मटर', '200601'),
    ('Field Pea', '200601'),
    ('Peas(Dry)', '200601'),
    ('Green Peas', '200602'),
    ('Peas Wet', '200602'),
    ('Pea Pod/Pea Cod/हरी मटर', '200602'),
    ('Field Pea', '200602'),
    ('Peas(Dry)', '200602'),
    ('Green Chilli', '400700'),
    ('Dry Chillies', '400700'),
    ('Chili Red', '400700'),
    ('Ginger(Green)', '401700'),
    ('Ginger(Dry)', '401700'),
    ('Coriander(Leaves)', '401000'),
    ('Corriander seed', '401000'),
    ('Methi(Leaves)', '401500'),
    ('Suva(Dill Seed)', '401300'),
    ('Turmeric(raw)', '402400'),
    ('Cardamom', '402200'),
    ('Cinamon(Dalchini)', '400800'),
    ('Sweet Corn', '101000'),
    ('Baby Corn', '101000'),
    ('Kodo Millet(Varagu)', '100700'),
    ('Kutki', '100900'),
    ('Rajgir', '100600'),
    ('Green Avare(W)', '200100'),
    ('Indian Beans(Seam)', '200100'),
    ('Field Bean(Anumulu)', '200100'),
    ('Surat Beans(Papadi)', '200100'),
    ('Gram Raw(Chholia)', '200400'),
    ('Cowpea(Veg)', '200500'),
    ('Alsandikai', '200500'),
    ('Lak(Teora)', '200800'),
    ('Pegeon Pea(Arhar Fali)', '201200'),
    ('Groundnut pods(raw)', '800400'),
    ('Groundnut pods (raw)', '800400'),
    ('Indian Colza(Sarson)', '800300'),
    ('Indian Colza(Sarson)', '800900'),
    ('Sanai/Sunhemp', '900400'),
    ('Tapioca', '1000100'),
    ('Cluster beans', '1000200'),
    ('Guar', '1000200'),
    ('Guar Seed(Cluster Beans Seed)', '701300'),
    ('Makhana(Foxnut)', '1000500'),
    ('Almond(Badam)', '500200'),
    ('Banana - Green', '500800'),
    ('Tender Coconut', '501400'),
    ('Amla(Nelli Kai)', '502100'),
    ('Ber(Zizyphus/Borehannu)', '502200'),
    ('Plum', '502500'),
    ('Kiwi Fruit', '502700'),
    ('Mango(Raw-Ripe)', '503200'),
    ('Mango (Raw-Ripe)', '503200'),
    ('Papaya(Raw)', '503900'),
    ('Mousambi(Sweet Lime)', '505300'),
    ('Seemebadnekai', '505800'),
    ('Yam(Ratalu)', '600300'),
    ('Yam', '600300'),
    ('Sponge gourd', '701500'),
    ('Knool Khol', '701700'),
    ('Onion Green', '702000'),
    ('Turnip', '703800'),
    ('Amaranthus', '703900'),
    ('Amranthas Red', '703900'),
    ('Fig(Anjura/Anjeer)', '1200800'),
    ('Jasmine', '1300200'),
    ('Chrysanthemum(Loose)', '1301100'),
    ('Lilly', '1302600'),
    ('Tube Rose(Single)', '1303400'),
    ('Tube Rose(Double)', '1303400'),
    ('Betal Leaves', '1400900'),
    ('Harrah', '1402400'),
    ('Mahedi', '1402500'),
    ('White Muesli', '1407700');

-- Names no market has reported yet
INSERT INTO mandi_commodities (name)
SELECT DISTINCT name FROM farm_crop_names
ON CONFLICT (name) DO NOTHING;

INSERT INTO mandi_farm_crops (commodity_id, crop_id)
SELECT m.id, c.id
FROM farm_crop_names n
JOIN mandi_commodities m ON m.name = n.name
JOIN crops c ON c.crop_code = n.crop_code
ON CONFLICT DO NOTHING;

COMMIT;
