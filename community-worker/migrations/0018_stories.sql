-- One story per person per day, with Telegram-style privacy: everyone who shares a group,
-- or a chosen circle drawn from those same people, minus an exclude list.
CREATE TABLE IF NOT EXISTS stories(
  id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL,
  photo TEXT NOT NULL,
  caption TEXT,
  day TEXT NOT NULL,
  privacy TEXT NOT NULL DEFAULT 'all',
  no_forward INTEGER NOT NULL DEFAULT 1,
  created_at INTEGER NOT NULL,
  removed INTEGER NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS stories_one_per_day ON stories(user_id, day);
CREATE INDEX IF NOT EXISTS stories_live ON stories(day, created_at);
CREATE TABLE IF NOT EXISTS story_audience(
  story_id TEXT NOT NULL,
  user_id TEXT NOT NULL,
  mode TEXT NOT NULL,
  PRIMARY KEY(story_id, user_id)
);
CREATE TABLE IF NOT EXISTS story_views(
  story_id TEXT NOT NULL,
  viewer_id TEXT NOT NULL,
  at INTEGER NOT NULL,
  PRIMARY KEY(story_id, viewer_id)
);
