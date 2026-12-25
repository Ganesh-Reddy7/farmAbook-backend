-- Mandi: more commodity names that AGMARKNET uses, with their crop and local names.
-- Adds rows to mandi_commodities and fills the names of rows the import has already added.
-- Run after 2026-12-26-mandi.sql. Can be run again.
--
-- To undo, set crop_id, name_te and name_hi of these names to null. Keep the rows: prices use them.
BEGIN;

INSERT INTO mandi_commodities (name, crop_id, name_te, name_hi)
SELECT m.name, c.id, m.name_te, m.name_hi
FROM (VALUES
    -- With a crop, the Telugu name comes from the crop
    ('Paddy(Fine/Superfine/Grade A)', '101700', NULL, 'धान'),
    ('Red gram/Arhar/Tur(whole)', '201200', NULL, 'अरहर'),
    ('Kabuli Chana(Chickpeas-White)', '200400', NULL, 'काबुली चना'),
    ('Mataki', '201000', NULL, 'मोठ'),
    ('Kodo Millet(Varagu)', '100800', NULL, 'कोदो'),
    ('Sunflower/Sunflower Seed', '801300', NULL, 'सूरजमुखी'),
    ('Isabgul(Psyllium)', '1403200', NULL, 'इसबगोल'),
    ('Elephant Yam(Suran)/Amorphophallus', '600100', NULL, 'जिमीकंद'),
    ('Custard Apple(Sharifa)', '501500', NULL, 'सीताफल'),
    ('Seetapal', '501500', NULL, 'सीताफल'),
    ('Thondekai', '701600', NULL, 'कुंदरू'),
    ('Little gourd(Kundru)', '701600', NULL, 'कुंदरू'),
    ('Pointed gourd(Parval)', '702100', NULL, 'परवल'),
    ('Spiny Gourd / Kartali(Kantola)', '703300', NULL, 'कंटोला'),
    ('Ladies Finger', '701900', NULL, 'भिंडी'),
    ('Guar', '701300', NULL, 'ग्वार फली'),
    ('Sweet Pumpkin', '702400', NULL, 'कद्दू'),
    ('Jack Fruit(Ripe)', '502300', NULL, 'पका कटहल'),
    ('Kinnow', '503100', NULL, 'किन्नू'),
    ('Pear(Marasebu)', '504200', NULL, 'नाशपाती'),
    ('Rose(Local)', '1303200', NULL, 'गुलाब'),
    ('Rose(Loose))', '1303200', NULL, 'गुलाब'),
    ('Marigold(Calcutta)', '1302900', NULL, 'गेंदा'),
    ('Marigold(loose)', '1302900', NULL, 'गेंदा'),
    ('Tube Rose(Loose)', '1303400', NULL, 'रजनीगंधा'),
    ('Tube Flower', '1303400', NULL, 'रजनीगंधा'),
    -- Without a crop: not in our list, or in a form farmers do not list
    ('Amaranthus', NULL, 'తోటకూర', 'चौलाई'),
    ('Green Avare(W)', NULL, 'పచ్చి చిక్కుడు', 'हरी सेम'),
    ('Indian Beans(Seam)', NULL, 'చిక్కుడుకాయ', 'सेम'),
    ('French Beans(Frasbean)', NULL, 'ఫ్రెంచ్ బీన్స్', 'फ्रेंच बीन्स'),
    ('Cowpea(Veg)', NULL, 'బొబ్బర్లు కాయ', 'बरबटी'),
    ('Mango(Raw-Ripe)', NULL, 'మామిడికాయ', 'कच्चा आम'),
    ('Yam(Ratalu)', NULL, 'పెండలం', 'रतालू'),
    ('Knool Khol', NULL, 'నూల్కోల్', 'गांठ गोभी'),
    ('Amla(Nelli Kai)', NULL, 'ఉసిరికాయ', 'आंवला'),
    ('Sweet Corn', NULL, 'స్వీట్ కార్న్', 'स्वीट कॉर्न'),
    ('Baby Corn', NULL, 'బేబీ కార్న్', 'बेबी कॉर्न'),
    ('Mushroom', NULL, 'పుట్టగొడుగులు', 'मशरूम'),
    ('Turnip', NULL, 'టర్నిప్', 'शलजम'),
    ('Betal Leaves', NULL, 'తమలపాకులు', 'पान के पत्ते'),
    ('Pea Pod/Pea Cod/हरी मटर', NULL, 'పచ్చి బఠానీలు', 'हरी मटर'),
    ('Peas(Dry)', NULL, 'ఎండు బఠానీలు', 'सूखी मटर'),
    ('Chilly Capsicum', NULL, 'క్యాప్సికం', 'शिमला मिर्च'),
    ('Rice(Fine/Superfine/Grade A)', NULL, 'బియ్యం', 'चावल'),
    ('Broken Rice', NULL, 'నూకలు', 'टूटा चावल'),
    ('Ground Nut Seed', NULL, 'వేరుశనగ గింజలు', 'मूंगफली दाना'),
    ('Groundnut(Split)', NULL, 'వేరుశనగ పప్పు', 'मूंगफली दाना'),
    ('Groundnut pods(raw)', NULL, 'పచ్చి వేరుశనగ', 'कच्ची मूंगफली'),
    ('Red gram split/Arhar dal/Tur dal', NULL, 'కంది పప్పు', 'अरहर दाल'),
    ('Pegeon Pea(Arhar Fali)', NULL, 'పచ్చి కందికాయ', 'अरहर फली'),
    ('Gram Raw(Chholia)', NULL, 'పచ్చి శనగలు', 'हरा चना'),
    ('Papaya(Raw)', NULL, 'పచ్చి బొప్పాయి', 'कच्चा पपीता'),
    ('Turmeric(raw)', NULL, 'పచ్చి పసుపు', 'कच्ची हल्दी'),
    ('Ber(Zizyphus/Borehannu)', NULL, 'రేగు పండు', 'बेर'),
    ('Tinda', NULL, 'టిండా', 'टिंडा'),
    ('Sponge gourd', NULL, 'నేతి బీరకాయ', 'गिलकी'),
    ('Long Melon(Kakri)', NULL, 'కక్రీ దోస', 'ककड़ी'),
    ('Fig(Anjura/Anjeer)', NULL, 'అంజూర', 'अंजीर'),
    ('Leafy Vegetable', NULL, 'ఆకుకూరలు', 'पत्तेदार सब्जी'),
    ('Coconut Oil', NULL, 'కొబ్బరి నూనె', 'नारियल तेल'),
    ('Cotton Seed', NULL, 'పత్తి గింజలు', 'बिनौला'),
    ('Sugar', NULL, 'చక్కెర', 'चीनी'),
    ('Wood', NULL, 'కలప', 'लकड़ी'),
    ('Firewood', NULL, 'వంట చెరకు', 'जलाऊ लकड़ी'),
    ('Fish', NULL, 'చేపలు', 'मछली'),
    ('Dry Fodder', NULL, 'ఎండు మేత', 'सूखा चारा'),
    ('Green Fodder', NULL, 'పచ్చి మేత', 'हरा चारा')
) AS m (name, crop_code, name_te, name_hi)
LEFT JOIN crops c ON c.crop_code = m.crop_code
ON CONFLICT (name) DO UPDATE
SET crop_id = excluded.crop_id, name_te = excluded.name_te, name_hi = excluded.name_hi;

COMMIT;
