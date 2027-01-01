-- Polls inside a group chat: anonymous or public, multi-answer, optional quiz mode.
CREATE TABLE IF NOT EXISTS polls(
 id TEXT PRIMARY KEY,
 group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
 message_id TEXT NOT NULL,
 question TEXT NOT NULL,
 options TEXT NOT NULL,
 anonymous INTEGER NOT NULL DEFAULT 0,
 multi INTEGER NOT NULL DEFAULT 0,
 quiz INTEGER NOT NULL DEFAULT 0,
 correct INTEGER,
 created_by TEXT NOT NULL REFERENCES profiles(id),
 at INTEGER NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS polls_message ON polls(message_id);
CREATE TABLE IF NOT EXISTS poll_votes(
 poll_id TEXT NOT NULL REFERENCES polls(id) ON DELETE CASCADE,
 user_id TEXT NOT NULL REFERENCES profiles(id),
 idx INTEGER NOT NULL,
 at INTEGER NOT NULL,
 PRIMARY KEY(poll_id,user_id,idx)
);
CREATE INDEX IF NOT EXISTS poll_votes_poll ON poll_votes(poll_id,idx);
