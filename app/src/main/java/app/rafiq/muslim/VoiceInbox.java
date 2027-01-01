package app.rafiq.muslim;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.ContentUris;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Parcelable;
import android.provider.MediaStore;
import android.service.notification.StatusBarNotification;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Incoming voice notes (WhatsApp, Telegram, Messenger, Signal, Instagram...). MediaListener is already a notification listener,
 * so when a message notification says "voice message" we keep a small record: who sent it, which app, when, and the sender's
 * picture. The media widget shows the newest unplayed record with a "جديد" badge; pressing play finds the audio file of the
 * note (WhatsApp keeps them in "WhatsApp Voice Notes") and plays it through VoiceService, so it behaves like any other track.
 * When an app does not give us the file (Telegram, Messenger...) the press opens its chat instead (the notification's own intent).
 * Only the notifications that look like a voice message are read; nothing else is stored, and nothing leaves the phone.
 */
final class VoiceInbox {
    private static final String PREFS = "voice_inbox", K = "items", AVATAR_DIR = "voice_av";
    private static final int KEEP = 12;
    private static final long FRESH_MS = 6L * 3600 * 1000; // an unplayed note stays "new" for six hours

    /** One received voice note. */
    static final class Item {
        String id = "", pkg = "", app = "", who = "", group = "", file = "", avatar = "";
        long ts;
        boolean isNew = true;
    }

    /** The notification's own "open the chat" intent, kept in memory only (a PendingIntent cannot be saved). */
    private static final java.util.HashMap<String, PendingIntent> opens = new java.util.HashMap<>();

    private static final Pattern DUR = Pattern.compile("(\\d{1,2}):(\\d{2})");

    // ------------------------------------------------------------------ detection
    /** Words / emoji that voice-message notifications of the common chat apps carry (any language the user has the apps in). */
    private static boolean looksVoice(String t) {
        if (t == null || t.isEmpty()) return false;
        String l = t.toLowerCase(Locale.ROOT);
        if (l.contains("\uD83C\uDFA4") || l.contains("\uD83C\uDF99") || l.contains("\uD83D\uDD0A") || l.contains("\uD83C\uDFA7")) return true; // microphone, studio mic, speaker, headphones
        String[] k = {"voice message", "voice note", "voice memo", "audio message", "sent a voice", "sent an audio", "voice clip",
                "رسالة صوتية", "رساله صوتيه", "ملاحظة صوتية", "مقطع صوتي", "تسجيل صوتي", "رسالة صوت", "ريكورد", "بصمة صوتية",
                "mensaje de voz", "nota de voz", "message vocal", "sprachnachricht", "mensagem de voz", "sesli mesaj", "pesan suara"};
        for (String w : k) if (l.contains(w)) return true;
        return false;
    }

    /** Called by MediaListener for every posted notification. Cheap checks first; never throws. */
    static void onPosted(Context c, StatusBarNotification sbn) {
        try {
            if (sbn == null || c.getPackageName().equals(sbn.getPackageName())) return;
            Notification n = sbn.getNotification();
            if (n == null) return;
            if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return; // the summary repeats the child notification
            if (Notification.CATEGORY_TRANSPORT.equals(n.category) || Notification.CATEGORY_CALL.equals(n.category)
                    || Notification.CATEGORY_PROGRESS.equals(n.category) || Notification.CATEGORY_SERVICE.equals(n.category)) return;
            Bundle e = n.extras;
            if (e == null) return;

            String title = str(e.getCharSequence(Notification.EXTRA_TITLE));
            String conv = str(e.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE));
            String text = str(e.getCharSequence(Notification.EXTRA_TEXT));
            String big = str(e.getCharSequence(Notification.EXTRA_BIG_TEXT));
            String who = "", body = text.isEmpty() ? big : text;

            // MessagingStyle: the last message carries the real sender and text
            Parcelable[] ms = e.getParcelableArray(Notification.EXTRA_MESSAGES);
            if (ms != null && ms.length > 0 && ms[ms.length - 1] instanceof Bundle) {
                Bundle m = (Bundle) ms[ms.length - 1];
                String mt = str(m.getCharSequence("text"));
                if (!mt.isEmpty()) body = mt;
                CharSequence sn = m.getCharSequence("sender");
                if (sn != null && sn.length() > 0) who = sn.toString().trim();
                else {
                    try { Parcelable sp = m.getParcelable("sender_person"); if (sp instanceof android.app.Person) { CharSequence pn = ((android.app.Person) sp).getName(); if (pn != null) who = pn.toString().trim(); } } catch (Throwable ignored) { }
                }
            }
            // inbox-style lines: the last one is the newest
            CharSequence[] lines = e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            if (lines != null && lines.length > 0 && lines[lines.length - 1] != null && !looksVoice(body)) { String ln = lines[lines.length - 1].toString(); if (looksVoice(ln)) body = ln; }

            if (!looksVoice(body)) return;

            // sender: "Alice: 🎤 0:07" (group chat) puts the name before the colon; a private chat has it as the title
            String group = "";
            int ci = body.indexOf(": ");
            if (who.isEmpty() && ci > 0 && ci < 40 && !looksVoice(body.substring(0, ci))) { who = body.substring(0, ci).trim(); group = title.isEmpty() ? conv : title; }
            if (who.isEmpty()) who = !title.isEmpty() ? title : conv;
            if (who.isEmpty()) who = MediaNow.appLabel(c, sbn.getPackageName());
            if (!conv.isEmpty() && !conv.equals(who) && group.isEmpty()) group = conv;

            Item it = new Item();
            it.pkg = sbn.getPackageName();
            it.app = MediaNow.appLabel(c, it.pkg);
            it.who = clip(who, 60);
            it.group = clip(group, 60);
            it.ts = sbn.getPostTime() > 0 ? sbn.getPostTime() : System.currentTimeMillis();
            it.id = it.pkg + "|" + it.who + "|" + it.ts;
            it.avatar = saveAvatar(c, n, it);
            if (n.contentIntent != null) synchronized (opens) { opens.put(it.pkg, n.contentIntent); }
            add(c, it);
            try { WxWidget.pushMedia(c); } catch (Throwable ignored) { }
        } catch (Throwable t) { Diag.log(c, "VOICE_POST", String.valueOf(t)); }
    }

    private static String str(CharSequence s) { return s == null ? "" : s.toString().trim(); }

    private static String clip(String s, int n) { return s.length() > n ? s.substring(0, n) : s; }

    // ------------------------------------------------------------------ avatar (the sender's picture from the notification)
    private static String saveAvatar(Context c, Notification n, Item it) {
        try {
            Bitmap b = null;
            Icon ic = n.getLargeIcon();
            if (ic != null) b = toBitmap(ic.loadDrawable(c));
            if (b == null) { Bitmap lb = null; try { lb = (Bitmap) n.extras.getParcelable(Notification.EXTRA_LARGE_ICON); } catch (Throwable ignored) { } b = lb; }
            if (b == null) return "";
            File d = new File(c.getFilesDir(), AVATAR_DIR);
            if (!d.exists()) d.mkdirs();
            String name = Integer.toHexString((it.pkg + "|" + it.who).hashCode()) + ".jpg";
            try (FileOutputStream f = new FileOutputStream(new File(d, name))) { b.compress(Bitmap.CompressFormat.JPEG, 92, f); }
            return name;
        } catch (Throwable t) { return ""; }
    }

    private static Bitmap toBitmap(Drawable d) {
        if (d == null) return null;
        if (d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() != null) return ((BitmapDrawable) d).getBitmap();
        int w = Math.max(1, d.getIntrinsicWidth()), h = Math.max(1, d.getIntrinsicHeight());
        Bitmap b = Bitmap.createBitmap(Math.min(w, 512), Math.min(h, 512), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        d.setBounds(0, 0, cv.getWidth(), cv.getHeight());
        d.draw(cv);
        return b;
    }

    static Bitmap avatar(Context c, Item it) {
        if (it == null || it.avatar.isEmpty()) return null;
        try { return android.graphics.BitmapFactory.decodeFile(new File(new File(c.getFilesDir(), AVATAR_DIR), it.avatar).getPath()); } catch (Throwable t) { return null; }
    }

    // ------------------------------------------------------------------ storage (newest first, a dozen at most)
    private static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    private static synchronized java.util.List<Item> load(Context c) {
        java.util.List<Item> out = new java.util.ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString(K, "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                Item it = new Item();
                it.id = o.optString("id"); it.pkg = o.optString("p"); it.app = o.optString("a"); it.who = o.optString("w"); it.group = o.optString("g");
                it.file = o.optString("f"); it.avatar = o.optString("v"); it.ts = o.optLong("t"); it.isNew = o.optBoolean("n", true);
                out.add(it);
            }
        } catch (Throwable ignored) { }
        return out;
    }

    private static synchronized void save(Context c, java.util.List<Item> l) {
        try {
            JSONArray a = new JSONArray();
            for (int i = 0; i < l.size() && i < KEEP; i++) {
                Item it = l.get(i);
                a.put(new JSONObject().put("id", it.id).put("p", it.pkg).put("a", it.app).put("w", it.who).put("g", it.group).put("f", it.file).put("v", it.avatar).put("t", it.ts).put("n", it.isNew));
            }
            sp(c).edit().putString(K, a.toString()).apply();
        } catch (Throwable ignored) { }
    }

    private static synchronized void add(Context c, Item it) {
        java.util.List<Item> l = load(c);
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).id.equals(it.id)) l.remove(i); // the same notification updated
        l.add(0, it);
        save(c, l);
    }

    /** The newest note that has not been played yet (and is not older than six hours), or null. */
    static synchronized Item newest(Context c) {
        long now = System.currentTimeMillis();
        for (Item it : load(c)) if (it.isNew && now - it.ts < FRESH_MS) return it;
        return null;
    }

    static synchronized Item byId(Context c, String id) {
        for (Item it : load(c)) if (it.id.equals(id)) return it;
        return null;
    }

    /** The note after / before the given one in time (for the widget's next / previous buttons while a note is the current track). */
    static synchronized Item neighbour(Context c, String id, boolean newer) {
        java.util.List<Item> l = load(c);
        for (int i = 0; i < l.size(); i++) if (l.get(i).id.equals(id)) { int j = newer ? i - 1 : i + 1; return j >= 0 && j < l.size() ? l.get(j) : null; }
        return null;
    }

    static synchronized void markPlayed(Context c, String id) {
        java.util.List<Item> l = load(c);
        boolean ch = false;
        for (Item it : l) if (it.id.equals(id) && it.isNew) { it.isNew = false; ch = true; }
        if (ch) save(c, l);
    }

    static synchronized void setFile(Context c, String id, String file) {
        java.util.List<Item> l = load(c);
        for (Item it : l) if (it.id.equals(id)) it.file = file;
        save(c, l);
    }

    /** What the widget shows for a note: the sender as the title, the app as the sub-line, the sender's picture as the cover. */
    static MediaNow.Snap toSnap(Context c, Item it) {
        MediaNow.Snap s = new MediaNow.Snap();
        s.title = it.who;
        s.artist = it.app.isEmpty() ? it.pkg : (it.group.isEmpty() ? it.app : it.app + " · " + it.group);
        s.pkg = it.pkg;
        s.voice = true;
        s.voiceId = it.id;
        s.fresh = it.isNew;
        s.art = avatar(c, it);
        if (s.art == null) s.art = MediaNow.appIcon(c, it.pkg);
        s.live = false;
        return s;
    }

    // ------------------------------------------------------------------ finding the audio file of a note
    /** Folder names the chat apps keep their voice notes in (only those the phone's media index or the file system lets us see). */
    private static String[] folders(String pkg) {
        if ("com.whatsapp.w4b".equals(pkg)) return new String[]{"WhatsApp Business Voice Notes", "WhatsApp Business/Media/WhatsApp Business Voice Notes"};
        if ("com.whatsapp".equals(pkg)) return new String[]{"WhatsApp Voice Notes", "WhatsApp/Media/WhatsApp Voice Notes"};
        if ("org.telegram.messenger".equals(pkg) || "org.telegram.messenger.web".equals(pkg)) return new String[]{"Telegram Audio", "Telegram/Telegram Audio"};
        return new String[]{};
    }

    /** Where the file of this note is: a content:// uri from the media index, or a plain file. Null when the app does not expose it. */
    static Uri findFile(Context c, Item it) {
        if (it == null) return null;
        try {
            if (!it.file.isEmpty()) {
                if (it.file.startsWith("/")) { File f = new File(it.file); if (f.exists() && f.length() > 0) return Uri.fromFile(f); }
                else return Uri.parse(it.file);
            }
            Uri u = fromMediaStore(c, it);
            if (u == null) u = fromDisk(c, it);
            if (u != null) setFile(c, it.id, u.getScheme() != null && u.getScheme().equals("file") ? u.getPath() : u.toString());
            return u;
        } catch (Throwable t) { Diag.log(c, "VOICE_FIND", String.valueOf(t)); return null; }
    }

    /** The media index lists voice notes as audio files once the app has written them; Android 13+ needs the audio-files permission, older versions the storage one. */
    private static Uri fromMediaStore(Context c, Item it) {
        if (!MediaNow.filesOn(c)) return null;
        String[] fs = folders(it.pkg);
        long since = it.ts / 1000L - 180L;
        Cursor q = null;
        try {
            Uri col = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
            String[] proj = Build.VERSION.SDK_INT >= 29
                    ? new String[]{MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.RELATIVE_PATH, MediaStore.Audio.Media.DATE_ADDED}
                    : new String[]{MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.DATA, MediaStore.Audio.Media.DATE_ADDED};
            q = c.getContentResolver().query(col, proj, MediaStore.Audio.Media.DATE_ADDED + ">=?", new String[]{String.valueOf(since)}, MediaStore.Audio.Media.DATE_ADDED + " DESC");
            if (q == null) return null;
            String app = it.app.toLowerCase(Locale.ROOT).replace(" ", "");
            int n = 0;
            while (q.moveToNext() && n++ < 60) {
                String name = q.getString(1) == null ? "" : q.getString(1), path = q.getString(2) == null ? "" : q.getString(2);
                String p = path.toLowerCase(Locale.ROOT);
                boolean ok = false;
                for (String f : fs) if (p.contains(f.toLowerCase(Locale.ROOT))) ok = true;
                if (!ok && fs.length == 0) ok = (!app.isEmpty() && p.contains(app) && (p.contains("voice") || p.contains("audio") || p.contains("ptt"))) || p.contains(it.pkg.toLowerCase(Locale.ROOT));
                if (!ok && name.startsWith("PTT-")) ok = it.pkg.startsWith("com.whatsapp");
                if (ok) return ContentUris.withAppendedId(col, q.getLong(0));
            }
        } catch (Throwable ignored) { } finally { if (q != null) try { q.close(); } catch (Throwable ignored) { } }
        return null;
    }

    /** Older phones (and phones where the app's media folder can be listed): the newest recent file in the voice-note folders. */
    private static Uri fromDisk(Context c, Item it) {
        String[] fs = folders(it.pkg);
        if (fs.length == 0) return null;
        try {
            File root = Environment.getExternalStorageDirectory();
            File[] bases = {new File(root, "Android/media/" + it.pkg), root};
            File best = null;
            for (File b : bases) {
                for (String f : fs) {
                    File dir = new File(b, f);
                    File[] weeks = dir.listFiles();
                    if (weeks == null) continue;
                    for (File w : weeks) {
                        File[] list = w.isDirectory() ? w.listFiles() : new File[]{w};
                        if (list == null) continue;
                        for (File x : list) if (x.isFile() && x.length() > 0 && x.lastModified() >= it.ts - 180_000L && (best == null || x.lastModified() > best.lastModified())) best = x;
                    }
                }
            }
            return best == null ? null : Uri.fromFile(best);
        } catch (Throwable t) { return null; }
    }

    /** Opens the chat that the notification belonged to (the fallback for apps that keep their voice notes private). */
    static boolean openChat(Context c, Item it) {
        try {
            PendingIntent pi;
            synchronized (opens) { pi = it == null ? null : opens.get(it.pkg); }
            if (pi != null) { pi.send(); return true; }
            android.content.Intent li = it == null ? null : c.getPackageManager().getLaunchIntentForPackage(it.pkg);
            if (li != null) { c.startActivity(li.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); return true; }
        } catch (Throwable t) { Diag.log(c, "VOICE_OPEN", String.valueOf(t)); }
        return false;
    }

    /** Length shown in a notification like "🎤 0:12" (seconds), 0 when there is none. */
    static int seconds(String text) {
        try { Matcher m = DUR.matcher(text == null ? "" : text); if (m.find()) return Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2)); } catch (Throwable ignored) { }
        return 0;
    }
}
