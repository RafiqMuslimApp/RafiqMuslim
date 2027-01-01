package app.rafiq.muslim;

import android.content.Context;
import android.net.Uri;
import android.webkit.WebResourceResponse;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.regex.Pattern;

/**
 * Country flags of the prayer-times page.
 * Flags are downloaded once, automatically, whenever the phone is online and are then kept in
 * files/flags, so the cards show their flag even with no internet at all.
 * The page keeps requesting https://flagcdn.com/w320/xx.png: this class answers those requests
 * from disk (or downloads + stores the file first when it is not stored yet).
 */
final class FlagCache {
    private static final String HOST = "flagcdn.com";
    private static final Pattern PATH = Pattern.compile("^/w320/[a-z]{2}\\.png$");
    private static final String[] ISO = {
        "eg", "sa", "ae", "qa", "kw", "bh", "om", "ye", "iq", "sy", "lb",
        "jo", "ps", "sd", "ly", "tn", "dz", "ma", "mr", "so", "dj", "km",
        "tr", "ir", "af", "pk", "in", "bd", "lk", "np", "bt", "mv", "my",
        "id", "bn", "sg", "th", "ph", "vn", "kh", "la", "mm", "cn", "hk",
        "tw", "jp", "kr", "kp", "mn", "kz", "uz", "kg", "tj", "tm", "az",
        "am", "ge", "cy", "tl", "ru", "by", "md", "ro", "bg", "gr", "al",
        "xk", "rs", "ba", "me", "mk", "hr", "si", "at", "ch", "de", "fr",
        "gb", "ie", "nl", "be", "lu", "es", "pt", "it", "mt", "dk", "se",
        "no", "fi", "is", "ee", "lv", "lt", "pl", "cz", "sk", "hu", "li",
        "mc", "ad", "sm", "va", "et", "er", "ss", "ke", "ug", "tz", "rw",
        "bi", "cd", "cg", "ao", "zm", "zw", "mw", "mz", "mg", "mu", "sc",
        "za", "na", "bw", "ls", "sz", "ng", "ne", "td", "ml", "bf", "sn",
        "gm", "gw", "gn", "sl", "lr", "ci", "gh", "tg", "bj", "cm", "ga",
        "gq", "cf", "cv", "st", "us", "ca", "mx", "gt", "bz", "sv", "hn",
        "ni", "cr", "pa", "cu", "jm", "ht", "do", "pr", "tt", "bb", "bs",
        "gd", "lc", "vc", "ag", "dm", "kn", "co", "ve", "gy", "sr", "ec",
        "pe", "bo", "br", "ar", "cl", "uy", "py", "au", "nz", "fj", "pg",
        "sb", "vu", "ws", "to", "ki", "fm", "mh", "pw", "nr", "tv"
    };
    private static volatile boolean running = false;

    private FlagCache() { }

    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), "flags");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** Answers a flagcdn.com request from disk; downloads it first if needed. Returns null for any other URL. */
    static WebResourceResponse intercept(Context c, Uri u) {
        try {
            if (u == null || !HOST.equals(u.getHost())) return null;
            String p = u.getPath();
            if (p == null || !PATH.matcher(p).matches()) return null;
            String iso = p.substring(p.length() - 6, p.length() - 4);
            File f = new File(dir(c), iso + ".png");
            if (!(f.isFile() && f.length() > 0)) download(c, iso);
            if (f.isFile() && f.length() > 0) {
                HashMap<String, String> h = new HashMap<>();
                h.put("Access-Control-Allow-Origin", "*");
                h.put("Cache-Control", "max-age=31536000");
                return new WebResourceResponse("image/png", null, 200, "OK", h, new FileInputStream(f));
            }
            // not stored and no internet: a clean 404 so the page keeps the green card background
            return new WebResourceResponse("image/png", null, 404, "Not Found", new HashMap<String, String>(), new ByteArrayInputStream(new byte[0]));
        } catch (Exception e) {
            return null;
        }
    }

    private static synchronized boolean download(Context c, String iso) {
        File f = new File(dir(c), iso + ".png");
        if (f.isFile() && f.length() > 0) return true;
        File part = new File(dir(c), iso + ".part");
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL("https://" + HOST + "/w320/" + iso + ".png").openConnection();
            con.setConnectTimeout(8000);
            con.setReadTimeout(12000);
            con.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36");
            if (con.getResponseCode() != 200) return false;
            String type = con.getContentType();
            if (type != null && !type.startsWith("image/")) return false;
            long n = 0;
            try (InputStream in = con.getInputStream(); OutputStream out = new FileOutputStream(part)) {
                byte[] b = new byte[8192];
                int r;
                while ((r = in.read(b)) > 0) { out.write(b, 0, r); n += r; if (n > 2_000_000) return false; }
            }
            if (n < 100) return false;
            return part.renameTo(f);
        } catch (Exception e) {
            return false;
        } finally {
            if (con != null) con.disconnect();
            if (part.exists()) part.delete();
        }
    }

    /** Downloads, in the background, every flag that is not stored yet. Safe to call as often as needed. */
    static void prefetch(final Context c) {
        if (running) return;
        final Context app = c.getApplicationContext();
        running = true;
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                try {
                    for (String iso : ISO) {
                        File f = new File(dir(app), iso + ".png");
                        if (f.isFile() && f.length() > 0) continue;
                        if (!download(app, iso)) break; // offline or blocked: stop, retry at the next call
                    }
                } finally {
                    running = false;
                }
            }
        }, "flag-prefetch");
        t.setDaemon(true);
        t.start();
    }

    /** true when every flag is stored on the phone. */
    static boolean complete(Context c) {
        for (String iso : ISO) {
            File f = new File(dir(c), iso + ".png");
            if (!(f.isFile() && f.length() > 0)) return false;
        }
        return true;
    }
}
