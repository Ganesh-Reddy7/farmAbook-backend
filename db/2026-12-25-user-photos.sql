-- Profile photos. Adds one table and changes nothing that exists.
-- Undo with: DROP TABLE user_photos;
CREATE TABLE user_photos (
    user_id    uuid PRIMARY KEY REFERENCES users (user_id) ON DELETE CASCADE,
    image      bytea        NOT NULL,
    updated_at timestamp(6) NOT NULL
);
