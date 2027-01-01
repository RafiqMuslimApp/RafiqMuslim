-- Organiser-chosen group size, khatma kinds, and per-part reading state.
ALTER TABLE groups ADD COLUMN max_members INTEGER NOT NULL DEFAULT 5;
ALTER TABLE groups ADD COLUMN kind TEXT NOT NULL DEFAULT 'friends';
CREATE TABLE claims(
 group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
 part INTEGER NOT NULL CHECK(part BETWEEN 1 AND 30),
 user_id TEXT REFERENCES profiles(id) ON DELETE SET NULL,
 status TEXT NOT NULL CHECK(status IN('reading','done')),
 updated_at INTEGER NOT NULL,
 PRIMARY KEY(group_id,part)
);
CREATE INDEX claims_by_user ON claims(user_id,group_id);
