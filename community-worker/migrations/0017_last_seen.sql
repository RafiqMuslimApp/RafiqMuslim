-- آخر ظهور: يُحدَّث عند كل طلب من المستخدم (بفاصل دقيقة على الأكثر)
ALTER TABLE profiles ADD COLUMN last_seen INTEGER NOT NULL DEFAULT 0;
