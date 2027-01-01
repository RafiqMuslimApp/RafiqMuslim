-- Emergency help on a part, and a tadabbur (reflection) board per khatma.
CREATE TABLE IF NOT EXISTS tadabbur(
 id TEXT PRIMARY KEY,
 group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
 author_id TEXT NOT NULL REFERENCES profiles(id),
 ref TEXT NOT NULL DEFAULT '',
 text TEXT NOT NULL,
 at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS tadabbur_group ON tadabbur(group_id,at DESC);

-- A part its reader cannot finish becomes open to volunteers.
CREATE TABLE IF NOT EXISTS claims_v2(
 group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
 part INTEGER NOT NULL CHECK(part BETWEEN 1 AND 30),
 user_id TEXT REFERENCES profiles(id) ON DELETE SET NULL,
 status TEXT NOT NULL CHECK(status IN('reading','done','help')),
 updated_at INTEGER NOT NULL,
 PRIMARY KEY(group_id,part)
);
INSERT OR REPLACE INTO claims_v2(group_id,part,user_id,status,updated_at) SELECT group_id,part,user_id,status,updated_at FROM claims;
DROP TABLE claims;
ALTER TABLE claims_v2 RENAME TO claims;
CREATE INDEX IF NOT EXISTS claims_by_user ON claims(user_id,group_id);
