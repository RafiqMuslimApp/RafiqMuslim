-- Who deleted a message and when. The deleted text is never kept.
ALTER TABLE messages ADD COLUMN deleted_by TEXT;
ALTER TABLE messages ADD COLUMN deleted_at INTEGER;
