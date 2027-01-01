-- Several stories per person per day, and a green-heart reaction on a story view.
DROP INDEX IF EXISTS stories_one_per_day;
CREATE INDEX IF NOT EXISTS stories_owner ON stories(user_id, created_at);
ALTER TABLE story_views ADD COLUMN liked INTEGER NOT NULL DEFAULT 0;
