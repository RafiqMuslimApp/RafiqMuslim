package app.rafiq.muslim;

import android.content.Context;
import org.json.JSONArray;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Adhans the user downloads from the internet (extra muezzins). They live in the app's private files folder (never the cache, which the
 * system may clear) and never touch the two bundled adhans (res/raw/adhan_regular.mp3 and res/raw/adhan_fajr.mp3).
 */
final class AdhanFiles {
    interface Progress { void on(int pct); }

    private static final long MAX_BYTES = 20L * 1024 * 1024;
    private static final long MIN_BYTES = 30000L;

    static File dir(Context c) {
        File d = new File(c.getFilesDir(), "adhan");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    static String safe(String id) { return id == null ? "" : id.replaceAll("[^A-Za-z0-9_\\-]", ""); }

    static File file(Context c, String id) { return new File(dir(c), safe(id) + ".mp3"); }

    static boolean has(Context c, String id) {
        if (safe(id).isEmpty()) return false;
        File f = file(c, id);
        return f.isFile() && f.length() > MIN_BYTES;
    }

    /** Ids of every downloaded adhan that is really on disk (the page trusts this list, not its own memory). */
    static JSONArray list(Context c) {
        JSONArray a = new JSONArray();
        try {
            File[] fs = dir(c).listFiles();
            if (fs != null) for (File f : fs) {
                String n = f.getName();
                if (n.endsWith(".mp3") && f.length() > MIN_BYTES) a.put(n.substring(0, n.length() - 4));
            }
        } catch (Exception ignored) { }
        return a;
    }

    /** Tries each address in turn; true only when a real audio file was saved. */
    static boolean download(Context c, String id, String[] urls, Progress p) {
        if (safe(id).isEmpty() || urls == null) return false;
        for (String u : urls) {
            try {
                if (fetch(c, id, u, p)) return true;
            } catch (Exception e) { Diag.log(c, "ADL_ERR", id + " " + u + " -> " + e); }
        }
        return false;
    }

    private static boolean fetch(Context c, String id, String url, Progress p) throws Exception {
        if (url == null || !url.startsWith("https://")) return false;
        File out = file(c, id), part = new File(out.getPath() + ".part");
        part.delete();
        HttpURLConnection h = null;
        try {
            String cur = url;
            boolean ok = false;
            for (int hop = 0; hop < 5; hop++) {
                h = (HttpURLConnection) new URL(cur).openConnection();
                h.setInstanceFollowRedirects(false);
                h.setConnectTimeout(15000);
                h.setReadTimeout(20000);
                h.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) RafiqMuslim");
                int code = h.getResponseCode();
                if (code >= 300 && code < 400) {
                    String loc = h.getHeaderField("Location");
                    h.disconnect();
                    if (loc == null) return false;
                    cur = new URL(new URL(cur), loc).toString();
                    if (!cur.startsWith("https://")) return false;
                    continue;
                }
                if (code != 200) { Diag.log(c, "ADL_HTTP", id + " http " + code); return false; }
                ok = true;
                break;
            }
            if (!ok) return false;
            String ct = h.getContentType();
            if (ct != null && ct.toLowerCase().contains("text/html")) return false; // an error page, not audio
            long total = h.getContentLengthLong(), got = 0;
            int last = -1;
            try (InputStream in = h.getInputStream(); FileOutputStream o = new FileOutputStream(part)) {
                byte[] buf = new byte[16384];
                int n;
                boolean first = true;
                while ((n = in.read(buf)) > 0) {
                    if (first) { // real MP3: "ID3" tag or an MPEG frame sync
                        first = false;
                        boolean id3 = n >= 3 && buf[0] == 'I' && buf[1] == 'D' && buf[2] == '3';
                        boolean sync = n >= 2 && (buf[0] & 0xFF) == 0xFF && (buf[1] & 0xE0) == 0xE0;
                        if (!id3 && !sync) return false;
                    }
                    o.write(buf, 0, n);
                    got += n;
                    if (got > MAX_BYTES) return false;
                    if (p != null && total > 0) {
                        int pct = (int) (got * 100 / total);
                        if (pct >= last + 5) { last = pct; p.on(Math.min(99, pct)); }
                    }
                }
            }
            if (got < MIN_BYTES) return false;
            out.delete();
            if (!part.renameTo(out)) return false;
            Diag.log(c, "ADL_OK", id + " saved " + got + " bytes");
            return true;
        } finally {
            if (h != null) h.disconnect();
            if (part.exists()) part.delete();
        }
    }
}
