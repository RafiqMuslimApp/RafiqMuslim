-- Edit a sent message; the bubble shows «عُدّلت» when edited_at is set.
ALTER TABLE messages ADD COLUMN edited_at INTEGER;
