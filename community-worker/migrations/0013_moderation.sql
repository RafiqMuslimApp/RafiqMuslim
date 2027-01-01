-- Owner/admin moderation is recorded so the group can see who did what, and when a mute ends.
CREATE TABLE IF NOT EXISTS mod_log(
 group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
 id TEXT NOT NULL,
 actor_id TEXT NOT NULL,
 target_id TEXT NOT NULL,
 action TEXT NOT NULL,
 until_at INTEGER,
 at INTEGER NOT NULL,
 PRIMARY KEY(group_id,id)
);
CREATE INDEX IF NOT EXISTS mod_log_group ON mod_log(group_id,at DESC);
