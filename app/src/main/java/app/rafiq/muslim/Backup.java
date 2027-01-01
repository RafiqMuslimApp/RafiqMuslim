package app.rafiq.muslim;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

/**
 * Silent on-phone mirror of the page's saved data (name, level, settings, progress...).
 * The page pushes its localStorage here after every save; if the WebView storage is ever wiped
 * the page asks for it back at start-up (AndroidNative.bkGet) and restores it before reading anything.
 * Lives in files/backup, so it follows the app through updates (and Android Auto Backup).
 */
final class Backup {
    private static final String DIR = "backup", MAIN = "mirror.json", PREV = "mirror.prev.json", TMP = "mirror.tmp";
    private static final long PREV_EVERY = 6L * 60 * 60 * 1000; // keep one older copy, refreshed at most every 6 h
    private static final int MAX = 8 * 1024 * 1024;

    private Backup() { }

    private static File dir(Context c) { File d = new File(c.getFilesDir(), DIR); if (!d.exists()) d.mkdirs(); return d; }

    private static boolean valid(String s) {
        if (s == null || s.length() < 20 || s.length() > MAX) return false;
        try { JSONObject o = new JSONObject(s); return "rafiq-muslim".equals(o.optString("app")) && o.optJSONObject("data") != null; }
        catch (Exception e) { return false; }
    }

    private static String slurp(File f) {
        if (!f.exists() || f.length() > MAX) return null;
        try (FileInputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream((int) f.length() + 16);
            byte[] buf = new byte[16384]; int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString("UTF-8");
        } catch (Exception e) { return null; }
    }

    private static void spit(File f, byte[] d) throws Exception {
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(d); o.getFD().sync(); }
    }

    /** The mirrored JSON, or "" when there is none (or it is damaged: then the older copy is tried). */
    static synchronized String read(Context c) {
        File d = dir(c);
        String s = slurp(new File(d, MAIN));
        if (valid(s)) return s;
        s = slurp(new File(d, PREV));
        return valid(s) ? s : "";
    }

    static synchronized void write(Context c, String json) {
        if (!valid(json)) return;
        try {
            File d = dir(c), main = new File(d, MAIN), prev = new File(d, PREV), tmp = new File(d, TMP);
            spit(tmp, json.getBytes("UTF-8"));
            if (main.exists() && (!prev.exists() || System.currentTimeMillis() - prev.lastModified() > PREV_EVERY)) {
                String old = slurp(main);
                if (valid(old)) spit(prev, old.getBytes("UTF-8"));
            }
            if (!tmp.renameTo(main)) { main.delete(); if (!tmp.renameTo(main)) Diag.log(c, "BK_ERR", "rename failed"); }
        } catch (Exception e) { Diag.log(c, "BK_ERR", "write " + e); }
    }
}
