-- Reactions accept the whole chat emoji panel; the Worker (RX) is now the only list of allowed emoji.
CREATE TABLE reactions_new(message_id TEXT NOT NULL REFERENCES messages(id) ON DELETE CASCADE,user_id TEXT NOT NULL REFERENCES profiles(id),emoji TEXT NOT NULL,PRIMARY KEY(message_id,user_id));
INSERT INTO reactions_new(message_id,user_id,emoji) SELECT message_id,user_id,emoji FROM reactions;
DROP TABLE reactions;
ALTER TABLE reactions_new RENAME TO reactions;
