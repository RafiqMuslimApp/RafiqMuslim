-- Global bans applied by the moderator: an email, or a device, or both.
CREATE TABLE IF NOT EXISTS global_bans(
  kind TEXT NOT NULL,
  value TEXT NOT NULL,
  reason TEXT,
  at INTEGER NOT NULL,
  PRIMARY KEY(kind, value)
);
