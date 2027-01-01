CREATE TABLE profiles (
 id TEXT PRIMARY KEY, username TEXT NOT NULL, username_norm TEXT NOT NULL UNIQUE,
 name TEXT NOT NULL, photo TEXT NOT NULL, level TEXT NOT NULL DEFAULT '', created_at INTEGER NOT NULL
);
CREATE TABLE groups (
 id TEXT PRIMARY KEY, owner_id TEXT NOT NULL REFERENCES profiles(id), name TEXT NOT NULL,
 photo TEXT NOT NULL DEFAULT '', wall TEXT NOT NULL DEFAULT '', created_at INTEGER NOT NULL
);
CREATE TABLE members (
 group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE, user_id TEXT NOT NULL REFERENCES profiles(id),
 slot INTEGER NOT NULL CHECK(slot BETWEEN 1 AND 5), role TEXT NOT NULL CHECK(role IN('owner','admin','member')),
 PRIMARY KEY(group_id,user_id), UNIQUE(group_id,slot)
);
CREATE INDEX members_by_user ON members(user_id,group_id);
CREATE TABLE slots(slot INTEGER PRIMARY KEY CHECK(slot BETWEEN 1 AND 5));
INSERT INTO slots VALUES(1),(2),(3),(4),(5);
CREATE TABLE invites(group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE,user_id TEXT NOT NULL REFERENCES profiles(id), at INTEGER NOT NULL, PRIMARY KEY(group_id,user_id));
CREATE INDEX invites_by_user ON invites(user_id,at);
CREATE TABLE bans(group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE,user_id TEXT NOT NULL REFERENCES profiles(id), at INTEGER NOT NULL, PRIMARY KEY(group_id,user_id));
CREATE TABLE completed(group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE, part INTEGER NOT NULL CHECK(part BETWEEN 1 AND 30), reader_id TEXT REFERENCES profiles(id) ON DELETE SET NULL, PRIMARY KEY(group_id,part));
CREATE INDEX completed_by_reader ON completed(reader_id);
CREATE TABLE blocks(blocker TEXT NOT NULL REFERENCES profiles(id), blocked TEXT NOT NULL REFERENCES profiles(id), PRIMARY KEY(blocker,blocked), CHECK(blocker<>blocked));
CREATE INDEX blocks_reverse ON blocks(blocked,blocker);
CREATE TABLE messages (
 seq INTEGER PRIMARY KEY AUTOINCREMENT, id TEXT NOT NULL UNIQUE, group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
 author_id TEXT NOT NULL REFERENCES profiles(id), nonce TEXT NOT NULL, text TEXT NOT NULL, at INTEGER NOT NULL, removed INTEGER NOT NULL DEFAULT 0,
 UNIQUE(group_id,author_id,nonce)
);
CREATE INDEX messages_group ON messages(group_id,seq DESC);
CREATE INDEX messages_rate ON messages(group_id,author_id,at);
CREATE TABLE reactions(message_id TEXT NOT NULL REFERENCES messages(id) ON DELETE CASCADE,user_id TEXT NOT NULL REFERENCES profiles(id),emoji TEXT NOT NULL CHECK(emoji IN('❤️','👍','🤲','😮','😢')),PRIMARY KEY(message_id,user_id));
CREATE TABLE reports (
 id TEXT PRIMARY KEY, message_id TEXT NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
 reporter TEXT NOT NULL REFERENCES profiles(id), target TEXT NOT NULL REFERENCES profiles(id), group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
 at INTEGER NOT NULL, resolved INTEGER NOT NULL DEFAULT 0, UNIQUE(message_id,reporter)
);
CREATE INDEX reports_recent ON reports(group_id,target,resolved,at,reporter);
CREATE INDEX reports_queue ON reports(resolved,at DESC);
CREATE TABLE mutes(group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE,user_id TEXT NOT NULL REFERENCES profiles(id),until_at INTEGER NOT NULL, PRIMARY KEY(group_id,user_id));
CREATE TABLE words(word TEXT PRIMARY KEY, pattern TEXT NOT NULL UNIQUE);
CREATE TABLE tickets(id TEXT PRIMARY KEY,group_id TEXT NOT NULL REFERENCES groups(id) ON DELETE CASCADE,user_id TEXT NOT NULL REFERENCES profiles(id),expires INTEGER NOT NULL);
CREATE INDEX tickets_expiry ON tickets(expires);
CREATE TRIGGER enforce_group_ban AFTER INSERT ON bans BEGIN
 DELETE FROM invites WHERE group_id=NEW.group_id AND user_id=NEW.user_id;
 DELETE FROM members WHERE group_id=NEW.group_id AND user_id=NEW.user_id AND role<>'owner';
END;
CREATE TRIGGER enforce_member_insert BEFORE INSERT ON members WHEN EXISTS(SELECT 1 FROM bans WHERE group_id=NEW.group_id AND user_id=NEW.user_id) BEGIN
 SELECT RAISE(ABORT,'group banned');
END;
CREATE TRIGGER clean_member_invite AFTER INSERT ON members BEGIN
 DELETE FROM invites WHERE group_id=NEW.group_id AND user_id=NEW.user_id;
END;
