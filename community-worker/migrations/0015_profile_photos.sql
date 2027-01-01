-- A member can keep several profile photos; the first one is the primary photo shown everywhere.
CREATE TABLE IF NOT EXISTS profile_photos(
 user_id TEXT NOT NULL REFERENCES profiles(id),
 id TEXT NOT NULL,
 photo TEXT NOT NULL,
 position INTEGER NOT NULL,
 PRIMARY KEY(user_id,id)
);
CREATE INDEX IF NOT EXISTS profile_photos_user ON profile_photos(user_id,position);
