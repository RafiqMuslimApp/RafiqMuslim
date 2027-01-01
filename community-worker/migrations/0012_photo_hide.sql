-- A member can hide their photos from specific people (by username).
CREATE TABLE IF NOT EXISTS photo_hide(
 user_id TEXT NOT NULL,
 hidden_from TEXT NOT NULL,
 at INTEGER NOT NULL,
 PRIMARY KEY(user_id,hidden_from)
);
CREATE INDEX IF NOT EXISTS photo_hide_by_target ON photo_hide(hidden_from);
