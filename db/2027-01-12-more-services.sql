-- Five more services: JCB, combine harvester, transplanting machine, straw baler, and motor and electrical repair.
--
-- Adds only rows to service_types and service_works, and gives the harvesting work of tractors a clearer name, so that
-- farmers do not take it for the combine harvester. Changes no tables. Can be run again. Needs
-- 2027-01-11-tractor-service.sql. Works with a running backend.
--
-- Undo, while nobody offers them:
--   DELETE FROM service_works WHERE type_code IN ('JCB', 'HARVESTER', 'TRANSPLANTER', 'BALER', 'MOTOR_REPAIR');
--   DELETE FROM service_types WHERE code IN ('JCB', 'HARVESTER', 'TRANSPLANTER', 'BALER', 'MOTOR_REPAIR');
BEGIN;

INSERT INTO service_types (code, name_en, name_te, name_hi, about_en, about_te, about_hi,
                           licence_en, licence_te, licence_hi, default_slots, position) VALUES
('JCB', 'JCB / Excavator', 'జేసీబీ సేవలు', 'जेसीबी सेवाएँ',
 'Digging, farm ponds, trenches and levelling', 'తవ్వకం, నీటి కుంటలు, కాలువలు, చదును చేయడం', 'खुदाई, खेत तालाब, नालियाँ और समतलीकरण',
 'Registration certificate (RC)', 'రిజిస్ట్రేషన్ సర్టిఫికేట్ (ఆర్‌సీ)', 'पंजीकरण प्रमाणपत्र (आरसी)',
 '06:00-10:00,10:00-14:00,14:00-18:00', 4),
('HARVESTER', 'Combine harvester', 'వరికోత యంత్రం (హార్వెస్టర్)', 'कंबाइन हार्वेस्टर',
 'Harvesting paddy, maize and other crops', 'వరి, మొక్కజొన్న, ఇతర పంటల కోత', 'धान, मक्का और अन्य फसलों की कटाई',
 'Registration certificate (RC)', 'రిజిస్ట్రేషన్ సర్టిఫికేట్ (ఆర్‌సీ)', 'पंजीकरण प्रमाणपत्र (आरसी)',
 '08:00-13:00,13:00-18:00', 5),
('TRANSPLANTER', 'Transplanting machine', 'వరి నాటు యంత్రం', 'धान रोपाई मशीन',
 'Transplanting paddy, with or without seedlings', 'నారుతో లేదా నారు లేకుండా వరి నాట్లు', 'पौध के साथ या बिना धान की रोपाई',
 'Purchase bill of the machine or business licence', 'యంత్రం కొనుగోలు బిల్లు లేదా వ్యాపార లైసెన్స్', 'मशीन का खरीद बिल या व्यवसाय लाइसेंस',
 '06:00-10:00,10:00-14:00,14:00-18:00', 6),
('BALER', 'Straw baler', 'గడ్డి కట్టలు కట్టే యంత్రం', 'पुआल बेलर',
 'Making bales of straw and bringing them home', 'గడ్డిని కట్టలు కట్టడం, ఇంటికి చేర్చడం', 'पुआल के गट्ठर बनाना और घर पहुँचाना',
 'Tractor RC or purchase bill of the baler', 'ట్రాక్టర్ ఆర్‌సీ లేదా బేలర్ కొనుగోలు బిల్లు', 'ट्रैक्टर की आरसी या बेलर का खरीद बिल',
 '08:00-13:00,13:00-18:00', 7),
('MOTOR_REPAIR', 'Motor and electrical repair', 'మోటారు, కరెంటు మరమ్మతు', 'मोटर और बिजली मरम्मत',
 'Motors, starters, wiring and pipelines', 'మోటార్లు, స్టార్టర్లు, వైరింగ్, పైపులైన్లు', 'मोटर, स्टार्टर, वायरिंग और पाइपलाइन',
 'Electrician certificate or business licence', 'ఎలక్ట్రీషియన్ సర్టిఫికేట్ లేదా వ్యాపార లైసెన్స్', 'इलेक्ट्रीशियन प्रमाणपत्र या व्यवसाय लाइसेंस',
 '08:00-10:00,10:00-12:00,14:00-16:00,16:00-18:00', 8)
ON CONFLICT (code) DO NOTHING;

INSERT INTO service_works (code, type_code, name_en, name_te, name_hi, unit, position) VALUES
('JCB_DIGGING',  'JCB', 'Digging and earth moving',      'మట్టి తవ్వకం, తరలింపు',         'खुदाई और मिट्टी हटाना',         'HOUR', 1),
('JCB_POND',     'JCB', 'Farm pond digging',             'నీటి కుంట తవ్వకం',              'खेत तालाब की खुदाई',            'HOUR', 2),
('JCB_TRENCH',   'JCB', 'Trenches for pipes and drains', 'పైపులు, కాలువల కోసం తవ్వకం',    'पाइप और नाली के लिए खुदाई',     'HOUR', 3),
('JCB_BUND',     'JCB', 'Bunds and field boundaries',    'గట్లు వేయడం',                   'मेड़ बनाना',                    'HOUR', 4),
('JCB_CLEARING', 'JCB', 'Clearing bushes and stumps',    'పొదలు, మొద్దులు తొలగించడం',     'झाड़ियाँ और ठूँठ हटाना',         'HOUR', 5),
('JCB_LEVELLING','JCB', 'Levelling land',                'భూమి చదును చేయడం',              'ज़मीन समतल करना',               'HOUR', 6),
('JCB_LOADING',  'JCB', 'Loading soil, sand or manure',  'మట్టి, ఇసుక, ఎరువు లోడింగ్',    'मिट्टी, रेत या खाद की लोडिंग',   'HOUR', 7),
('HARVESTER_PADDY',       'HARVESTER', 'Paddy harvesting, wheel machine',          'వరి కోత, టైర్ల యంత్రం',          'धान की कटाई, पहिए वाली मशीन',   'ACRE', 1),
('HARVESTER_PADDY_TRACK', 'HARVESTER', 'Paddy harvesting in wet fields, track machine', 'తడి పొలంలో వరి కోత, చైన్ యంత్రం', 'गीले खेत में धान की कटाई, चेन वाली मशीन', 'HOUR', 2),
('HARVESTER_MAIZE',       'HARVESTER', 'Maize harvesting',              'మొక్కజొన్న కోత',                 'मक्का की कटाई',                 'ACRE', 3),
('HARVESTER_OTHER',       'HARVESTER', 'Harvesting other crops',        'ఇతర పంటల కోత',                   'अन्य फसलों की कटाई',            'ACRE', 4),
('TRANSPLANTER_PLANTING', 'TRANSPLANTER', 'Transplanting your seedlings', 'మీ నారుతో నాట్లు వేయడం',        'आपकी पौध की रोपाई',             'ACRE', 1),
('TRANSPLANTER_FULL',     'TRANSPLANTER', 'Seedlings and transplanting',  'నారు పెంచి నాట్లు వేయడం',       'पौध तैयार करना और रोपाई',        'ACRE', 2),
('TRANSPLANTER_NURSERY',  'TRANSPLANTER', 'Growing seedlings in trays',   'ట్రేలలో నారు పెంచడం',           'ट्रे में पौध तैयार करना',         'ACRE', 3),
('BALER_ROUND',     'BALER', 'Making round bales',                   'గుండ్రని గడ్డి కట్టలు కట్టడం',         'गोल गट्ठर बनाना',                     'ACRE', 1),
('BALER_SQUARE',    'BALER', 'Making square bales',                  'చదరపు గడ్డి కట్టలు కట్టడం',            'चौकोर गट्ठर बनाना',                   'ACRE', 2),
('BALER_TRANSPORT', 'BALER', 'Bringing bales home',           'గడ్డి కట్టలను ఇంటికి చేర్చడం',    'गट्ठर घर पहुँचाना',              'HOUR', 3),
('MOTOR_REPAIR_MOTOR',    'MOTOR_REPAIR', 'Motor or pump repair',         'మోటారు, పంపు మరమ్మతు',        'मोटर या पंप की मरम्मत',          'JOB', 1),
('MOTOR_REPAIR_REWINDING','MOTOR_REPAIR', 'Motor rewinding',              'మోటారు రీవైండింగ్',           'मोटर रीवाइंडिंग',                'JOB', 2),
('MOTOR_REPAIR_LIFTING',  'MOTOR_REPAIR', 'Taking a motor out of a borewell', 'బోరు నుండి మోటారు బయటకు తీయడం', 'बोरवेल से मोटर निकालना',     'JOB', 3),
('MOTOR_REPAIR_STARTER',  'MOTOR_REPAIR', 'Starter or panel repair',      'స్టార్టర్, ప్యానెల్ మరమ్మతు',  'स्टार्टर या पैनल की मरम्मत',      'JOB', 4),
('MOTOR_REPAIR_WIRING',   'MOTOR_REPAIR', 'Wiring and cables',            'వైరింగ్, కేబుళ్ల పని',         'वायरिंग और केबल',                'JOB', 5),
('MOTOR_REPAIR_PIPELINE', 'MOTOR_REPAIR', 'Pipeline leaks',               'పైపులైన్ లీకేజీ మరమ్మతు',      'पाइपलाइन लीकेज की मरम्मत',       'JOB', 6)
ON CONFLICT (code) DO NOTHING;

UPDATE service_works
SET name_en = 'Harvesting with a tractor', name_te = 'ట్రాక్టర్ హార్వెస్టర్‌తో కోత', name_hi = 'ट्रैक्टर हार्वेस्टर से कटाई'
WHERE code = 'TRACTOR_HARVESTER';

COMMIT;
