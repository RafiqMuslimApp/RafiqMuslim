-- Each member controls whether they can be found by username and which groups notify them.
CREATE TABLE IF NOT EXISTS user_settings(
 user_id TEXT NOT NULL PRIMARY KEY REFERENCES profiles(id),
 findable INTEGER NOT NULL DEFAULT 1,
 notify_default INTEGER NOT NULL DEFAULT 1,
 updated_at INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS group_notify(
 group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
 user_id TEXT NOT NULL REFERENCES profiles(id),
 on_ INTEGER NOT NULL DEFAULT 1,
 PRIMARY KEY(group_id,user_id)
);
