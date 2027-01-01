-- Device push tokens for group message notifications.
CREATE TABLE devices(
 user_id TEXT NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
 token TEXT NOT NULL,
 platform TEXT NOT NULL CHECK(platform IN('android','ios')),
 updated_at INTEGER NOT NULL,
 PRIMARY KEY(user_id,token)
);
CREATE INDEX devices_by_user ON devices(user_id);
