-- Message kind (text/ayah/dhikr/dua) with its app source, plus moderator pins.
ALTER TABLE messages ADD COLUMN kind TEXT NOT NULL DEFAULT 'text';
ALTER TABLE messages ADD COLUMN src TEXT;
CREATE TABLE IF NOT EXISTS pins(
 group_id TEXT NOT NULL,
 message_id TEXT NOT NULL,
 by_user TEXT NOT NULL,
 at INTEGER NOT NULL,
 PRIMARY KEY(group_id,message_id)
);
