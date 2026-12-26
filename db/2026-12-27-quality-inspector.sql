-- Adds the QUALITY_INSPECTOR role: sees requested crop inspections and saves their result, nothing else of the
-- market administration. Adds one row to roles. Changes nothing that exists. Can be run again.
--
-- Nobody can choose the role in the app. To make a user an inspector: let them sign up as a buyer, run the
-- following with their phone number, and let them log in again:
--
--   UPDATE user_roles SET role_id = (SELECT role_id FROM roles WHERE name = 'QUALITY_INSPECTOR')
--   WHERE user_id = (SELECT user_id FROM users WHERE phone = '...')
--     AND role_id = (SELECT role_id FROM roles WHERE name = 'BUYER');
--
-- Undo with:
--   DELETE FROM roles WHERE name = 'QUALITY_INSPECTOR';   -- only while no user has the role
INSERT INTO roles (role_id, name)
SELECT gen_random_uuid(), 'QUALITY_INSPECTOR'
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'QUALITY_INSPECTOR');
