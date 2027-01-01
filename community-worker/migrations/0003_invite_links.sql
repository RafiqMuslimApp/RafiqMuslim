-- Single-group invite links with expiry and a use cap. Only a hash of the token is stored.
CREATE TABLE invite_links(
 id TEXT PRIMARY KEY,
 group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
 token_hash TEXT NOT NULL UNIQUE,
 created_by TEXT NOT NULL REFERENCES profiles(id),
 created_at INTEGER NOT NULL,
 expires_at INTEGER NOT NULL,
 max_uses INTEGER NOT NULL CHECK(max_uses BETWEEN 1 AND 50),
 uses INTEGER NOT NULL DEFAULT 0,
 revoked INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX invite_links_group ON invite_links(group_id,revoked);
