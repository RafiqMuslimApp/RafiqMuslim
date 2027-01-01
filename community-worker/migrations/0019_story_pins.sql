-- Stories on the profile: up to three pinned, and an archive that hides a story without deleting it.
ALTER TABLE stories ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0;
ALTER TABLE stories ADD COLUMN archived INTEGER NOT NULL DEFAULT 0;
CREATE INDEX IF NOT EXISTS stories_pinned ON stories(user_id, pinned, archived);
