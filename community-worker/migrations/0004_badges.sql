-- Achievement badges and a completed-khatma log per member.
CREATE TABLE user_badges(
 user_id TEXT NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
 badge TEXT NOT NULL,
 earned_at INTEGER NOT NULL,
 PRIMARY KEY(user_id,badge)
);
CREATE INDEX user_badges_by_user ON user_badges(user_id,earned_at);
