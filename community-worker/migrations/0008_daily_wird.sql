-- Daily wird (reading portion), its reminder, and the group tasbih counter.
CREATE TABLE IF NOT EXISTS wird_settings(
 group_id TEXT NOT NULL,
 user_id TEXT NOT NULL,
 target INTEGER NOT NULL DEFAULT 4 CHECK(target BETWEEN 1 AND 20),
 remind_at TEXT,
 offset_min INTEGER NOT NULL DEFAULT 0 CHECK(offset_min BETWEEN -720 AND 840),
 updated_at INTEGER NOT NULL,
 PRIMARY KEY(group_id,user_id)
);
CREATE TABLE IF NOT EXISTS wird(
 group_id TEXT NOT NULL,
 user_id TEXT NOT NULL,
 day TEXT NOT NULL,
 pages INTEGER NOT NULL DEFAULT 0,
 done INTEGER NOT NULL DEFAULT 0,
 updated_at INTEGER NOT NULL,
 PRIMARY KEY(group_id,user_id,day)
);
CREATE INDEX IF NOT EXISTS wird_by_user ON wird(user_id,done);
CREATE TABLE IF NOT EXISTS tasbih(
 group_id TEXT NOT NULL,
 user_id TEXT NOT NULL,
 day TEXT NOT NULL,
 count INTEGER NOT NULL DEFAULT 0,
 updated_at INTEGER NOT NULL,
 PRIMARY KEY(group_id,user_id,day)
);
CREATE INDEX IF NOT EXISTS tasbih_by_day ON tasbih(group_id,day);
