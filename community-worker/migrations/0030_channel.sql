CREATE TABLE IF NOT EXISTS channel(id INTEGER PRIMARY KEY CHECK(id=1), name TEXT NOT NULL, about TEXT NOT NULL DEFAULT '', photo TEXT NOT NULL DEFAULT '');
CREATE TABLE IF NOT EXISTS channel_posts(id INTEGER PRIMARY KEY AUTOINCREMENT, text TEXT NOT NULL, photo TEXT NOT NULL DEFAULT '', at INTEGER NOT NULL);
INSERT OR IGNORE INTO channel(id,name,about) VALUES(1,'رفيق المسلم','القناة الرسمية لتطبيق رفيق المسلم: كل جديد في التطبيق من مزايا وتحديثات وإصلاحات وتنبيهات مهمة، في مكان واحد.');
