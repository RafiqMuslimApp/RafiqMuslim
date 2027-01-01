-- Media messages (photo / video / voice / sticker). Bytes live in Supabase Storage;
-- the row keeps only the object path and what the bubble must show.
ALTER TABLE messages ADD COLUMN media_path TEXT;
ALTER TABLE messages ADD COLUMN media_kind TEXT;
ALTER TABLE messages ADD COLUMN media_mime TEXT;
ALTER TABLE messages ADD COLUMN media_bytes INTEGER;
ALTER TABLE messages ADD COLUMN media_ms INTEGER;
ALTER TABLE messages ADD COLUMN media_w INTEGER;
ALTER TABLE messages ADD COLUMN media_h INTEGER;
ALTER TABLE messages ADD COLUMN media_hd INTEGER NOT NULL DEFAULT 0;
ALTER TABLE messages ADD COLUMN media_thumb TEXT;
