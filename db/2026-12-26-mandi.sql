-- Mandi: daily market prices published by AGMARKNET on data.gov.in.
-- Adds new tables only. Changes nothing that exists.
-- Run once, before starting a backend that has the mandi module.
--
-- Prices are in rupees per quintal (100 kg). About 10,000 to 20,000 rows arrive per day.
--
-- Undo with:
--   DROP TABLE mandi_follows, mandi_prices, mandi_markets, mandi_commodities;
BEGIN;

-- What is traded, by the name AGMARKNET uses. The import adds names it does not know yet.
CREATE TABLE mandi_commodities (
    id      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name    varchar(150) NOT NULL UNIQUE,
    -- Only when the price is for the crop as farmers sell it. Milled rice, dal or dry chilli have
    -- another price than the crop, so they have no crop but names of their own.
    crop_id uuid REFERENCES crops (id),
    name_te varchar(150),
    name_hi varchar(150)
);
CREATE INDEX idx_mandi_commodities_crop ON mandi_commodities (crop_id);

CREATE TABLE mandi_markets (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    state_id      uuid         NOT NULL REFERENCES states (id),
    district_id   uuid         REFERENCES districts (id),   -- null when the name is not in our list
    district_name varchar(150) NOT NULL,
    name          varchar(150) NOT NULL,
    UNIQUE (state_id, district_name, name)
);
CREATE INDEX idx_mandi_markets_district ON mandi_markets (district_id);

CREATE TABLE mandi_prices (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    commodity_id uuid           NOT NULL REFERENCES mandi_commodities (id),
    market_id    uuid           NOT NULL REFERENCES mandi_markets (id),
    variety      varchar(150)   NOT NULL,
    grade        varchar(100)   NOT NULL,
    price_date   date           NOT NULL,
    min_price    numeric(12, 2) NOT NULL CHECK (min_price > 0),
    max_price    numeric(12, 2) NOT NULL CHECK (max_price >= min_price),
    modal_price  numeric(12, 2) NOT NULL CHECK (modal_price > 0),   -- what most of the crop was sold for
    -- Lets the same day be imported again
    UNIQUE (commodity_id, market_id, variety, grade, price_date)
);
CREATE INDEX idx_mandi_prices_commodity_date ON mandi_prices (commodity_id, price_date);
CREATE INDEX idx_mandi_prices_date ON mandi_prices (price_date);

-- Commodities a user wants to see first
CREATE TABLE mandi_follows (
    user_id      uuid NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    commodity_id uuid NOT NULL REFERENCES mandi_commodities (id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, commodity_id)
);

-- Telugu names come from the crop. Our crop list has no Hindi names.
INSERT INTO mandi_commodities (name, crop_id, name_hi)
SELECT m.name, c.id, m.name_hi
FROM (VALUES
    ('Paddy(Common)', '101700', 'धान'),
    ('Paddy(Dhan)(Common)', '101700', 'धान'),
    ('Paddy(Basmati)', '101701', 'बासमती धान'),
    ('Paddy(Dhan)(Basmati)', '101701', 'बासमती धान'),
    ('Wheat', '101900', 'गेहूं'),
    ('Maize', '101000', 'मक्का'),
    ('Barley(Jau)', '100100', 'जौ'),
    ('Barley (Jau)', '100100', 'जौ'),
    ('Jowar(Sorghum)', '101800', 'ज्वार'),
    ('Bajra(Pearl Millet/Cumbu)', '101300', 'बाजरा'),
    ('Ragi(Finger Millet)', '100400', 'रागी'),
    ('Ragi (Finger Millet)', '100400', 'रागी'),
    ('Foxtail Millet(Navane)', '100500', 'कंगनी'),
    ('Arhar(Tur/Red Gram)(Whole)', '201200', 'अरहर'),
    ('Arhar (Tur/Red Gram)(Whole)', '201200', 'अरहर'),
    ('Green Gram(Moong)(Whole)', '201100', 'मूंग'),
    ('Green Gram (Moong)(Whole)', '201100', 'मूंग'),
    ('Black Gram(Urd Beans)(Whole)', '201400', 'उड़द'),
    ('Black Gram (Urd Beans)(Whole)', '201400', 'उड़द'),
    ('Bengal Gram(Gram)(Whole)', '200400', 'चना'),
    ('Lentil(Masur)(Whole)', '200900', 'मसूर'),
    ('Lentil (Masur)(Whole)', '200900', 'मसूर'),
    ('Kulthi(Horse Gram)', '200700', 'कुलथी'),
    ('Moath Dal', '201000', 'मोठ'),
    ('Cowpea(Lobia/Karamani)', '200500', 'लोबिया'),
    ('Cowpea (Lobia/Karamani)', '200500', 'लोबिया'),
    ('Groundnut', '800400', 'मूंगफली'),
    ('Mustard', '800500', 'सरसों'),
    ('Soyabean', '801200', 'सोयाबीन'),
    ('Sunflower', '801300', 'सूरजमुखी'),
    ('Safflower', '801000', 'कुसुम'),
    ('Sesamum(Sesame,Gingelly,Til)', '801100', 'तिल'),
    ('Niger Seed(Ramtil)', '800800', 'रामतिल'),
    ('Niger Seed (Ramtil)', '800800', 'रामतिल'),
    ('Linseed', '800700', 'अलसी'),
    ('Castor Seed', '800200', 'अरंडी'),
    ('Cotton', '900500', 'कपास'),
    ('Jute', '900200', 'जूट'),
    ('Sugarcane', '300200', 'गन्ना'),
    ('Tobacco', '1000800', 'तंबाकू'),
    ('Arecanut(Betelnut/Supari)', '1200100', 'सुपारी'),
    ('Coconut', '501400', 'नारियल'),
    ('Cashewnuts', '501200', 'काजू'),
    ('Rubber', '1201100', 'रबर'),
    ('Turmeric', '402400', 'हल्दी'),
    ('Garlic', '401600', 'लहसुन'),
    ('Black pepper', '400400', 'काली मिर्च'),
    ('Ajwan', '400100', 'अजवाइन'),
    ('Cummin Seed(Jeera)', '401100', 'जीरा'),
    ('Tamarind Fruit', '402300', 'इमली'),
    ('Methi Seeds', '401500', 'मेथी दाना'),
    ('Soanf', '401400', 'सौंफ'),
    ('Isabgul (Psyllium)', '1403200', 'इसबगोल'),
    ('Guar Seed(Cluster Beans Seed)', '1000200', 'ग्वार बीज'),
    ('Onion', '702000', 'प्याज'),
    ('Potato', '702300', 'आलू'),
    ('Tomato', '703600', 'टमाटर'),
    ('Brinjal', '700500', 'बैंगन'),
    ('Bhindi(Ladies Finger)', '701900', 'भिंडी'),
    ('Cabbage', '700800', 'पत्ता गोभी'),
    ('Cauliflower', '701000', 'फूल गोभी'),
    ('Carrot', '700900', 'गाजर'),
    ('Beetroot', '700200', 'चुकंदर'),
    ('Raddish', '702500', 'मूली'),
    ('Spinach', '702900', 'पालक'),
    ('Cucumbar(Kheera)', '701400', 'खीरा'),
    ('Bitter gourd', '700300', 'करेला'),
    ('Bottle gourd', '700400', 'लौकी'),
    ('Ridgeguard(Tori)', '702700', 'तोरई'),
    ('Snakeguard', '702800', 'चिचिंडा'),
    ('Ashgourd', '700100', 'पेठा'),
    ('Pumpkin', '702400', 'कद्दू'),
    ('Pointed gourd (Parval)', '702100', 'परवल'),
    ('Cluster beans', '701300', 'ग्वार फली'),
    ('Little gourd (Kundru)', '701600', 'कुंदरू'),
    ('Drumstick', '600400', 'सहजन'),
    ('Colacasia', '600500', 'अरबी'),
    ('Elephant Yam (Suran)', '600100', 'जिमीकंद'),
    ('Sweet Potato', '1000600', 'शकरकंद'),
    ('Tapioca', '1000700', 'टैपिओका'),
    ('Banana', '500800', 'केला'),
    ('Mango', '503200', 'आम'),
    ('Papaya', '503900', 'पपीता'),
    ('Guava', '502000', 'अमरूद'),
    ('Grapes', '501900', 'अंगूर'),
    ('Pomegranate', '504500', 'अनार'),
    ('Water Melon', '505600', 'तरबूज'),
    ('Karbuja(Musk Melon)', '503500', 'खरबूजा'),
    ('Apple', '500400', 'सेब'),
    ('Pineapple', '504300', 'अनानास'),
    ('Lemon', '502900', 'नींबू'),
    ('Lime', '500100', 'नींबू'),
    ('Mousambi(Sweet Lime)', '503300', 'मौसंबी'),
    ('Orange', '503100', 'संतरा'),
    ('Chikoos(Sapota)', '505000', 'चीकू'),
    ('Jack Fruit', '502300', 'कटहल'),
    ('Custard Apple (Sharifa)', '501500', 'सीताफल')
) AS m (name, crop_code, name_hi)
JOIN crops c ON c.crop_code = m.crop_code;

INSERT INTO mandi_commodities (name, name_te, name_hi) VALUES
    ('Rice', 'బియ్యం', 'चावल'),
    ('Green Chilli', 'పచ్చి మిర్చి', 'हरी मिर्च'),
    ('Dry Chillies', 'ఎండు మిర్చి', 'सूखी लाल मिर्च'),
    ('Chili Red', 'ఎర్ర మిర్చి', 'लाल मिर्च'),
    ('Capsicum', 'క్యాప్సికం', 'शिमला मिर्च'),
    ('Ginger(Green)', 'పచ్చి అల్లం', 'अदरक'),
    ('Ginger(Dry)', 'శొంఠి', 'सोंठ'),
    ('Coriander(Leaves)', 'కొత్తిమీర', 'हरा धनिया'),
    ('Corriander seed', 'ధనియాలు', 'धनिया बीज'),
    ('Methi(Leaves)', 'మెంతి కూర', 'मेथी'),
    ('Mint(Pudina)', 'పుదీనా', 'पुदीना'),
    ('Onion Green', 'ఉల్లి కాడలు', 'हरा प्याज'),
    ('Banana - Green', 'పచ్చి అరటికాయ', 'कच्चा केला'),
    ('Mango (Raw-Ripe)', 'మామిడికాయ', 'कच्चा आम'),
    ('Tender Coconut', 'కొబ్బరి బొండం', 'नारियल पानी'),
    ('Copra', 'ఎండు కొబ్బరి', 'खोपरा'),
    ('Groundnut pods (raw)', 'పచ్చి వేరుశనగ', 'कच्ची मूंगफली'),
    ('Green Peas', 'పచ్చి బఠానీలు', 'हरी मटर'),
    ('Peas Wet', 'పచ్చి బఠానీలు', 'गीली मटर'),
    ('Beans', 'బీన్స్', 'फलियां'),
    ('Arhar Dal(Tur Dal)', 'కంది పప్పు', 'अरहर दाल'),
    ('Green Gram Dal(Moong Dal)', 'పెసర పప్పు', 'मूंग दाल'),
    ('Black Gram Dal(Urd Dal)', 'మినప పప్పు', 'उड़द दाल'),
    ('Bengal Gram Dal(Chana Dal)', 'శనగ పప్పు', 'चना दाल'),
    ('Masur Dal', 'ఎర్ర కంది పప్పు', 'मसूर दाल'),
    ('Wheat Atta', 'గోధుమ పిండి', 'गेहूं का आटा'),
    ('Gur(Jaggery)', 'బెల్లం', 'गुड़'),
    ('Mustard Oil', 'ఆవ నూనె', 'सरसों का तेल');

COMMIT;
