-- Who has read up to which message in each group (read times / «قرأها»).
CREATE TABLE IF NOT EXISTS reads(
 group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
 user_id TEXT NOT NULL REFERENCES profiles(id),
 last_seq INTEGER NOT NULL,
 at INTEGER NOT NULL,
 PRIMARY KEY(group_id,user_id)
);
CREATE INDEX IF NOT EXISTS reads_group ON reads(group_id,last_seq);
