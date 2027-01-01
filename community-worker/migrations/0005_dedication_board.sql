-- Dedication khatmas carry the name of the person it is gifted for and a dua.
ALTER TABLE groups ADD COLUMN dedication_name TEXT NOT NULL DEFAULT '';
ALTER TABLE groups ADD COLUMN dedication_dua TEXT NOT NULL DEFAULT '';
