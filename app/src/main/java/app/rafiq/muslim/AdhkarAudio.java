package app.rafiq.muslim;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Real reciter audio (Mishary Alafasy, Islamic Network CDN - the same source and URL pattern the page's Quran player uses) for the
 * adhkar that are Quran verses. Clips are downloaded once into the app's private storage and played from there, so the reminder
 * works with the app closed, offline and in Doze: nothing is fetched at notification time. A dhikr with no cached clip is read by the
 * phone's text-to-speech voice instead (see SpeakService), so a reminder is never lost.
 *
 * Only whole verses are listed. A dhikr whose text is part of a verse (e.g. the riding dua, which starts mid-verse) is NOT listed,
 * because the recording would read words the notification does not contain.
 * To add a dhikr: put its id (from data-adhkar in index.html) and the global ayah number(s) below, or any direct mp3 URL.
 */
final class AdhkarAudio {
    private AdhkarAudio() { }

    private static final String BASE = "https://cdn.islamic.network/quran/audio/128/ar.alafasy/";
    private static final String HISN = "https://www.hisnmuslim.com/audio/ar/";
    // Clips cut out of the hisnmuslim recordings (same reciter) where the site only records the morning wording of a dhikr that
    // also has an evening one: m10 and m15 without the evening sentence appended, e10 the evening sentence on its own.
    private static final String HOSTED = "https://rafiq-community.rfyqalmslm60.workers.dev/dl/";
    private static final Map<String, String[]> CLIPS = new HashMap<>();
    static {
        CLIPS.put("s2", new String[]{ BASE + "262.mp3" }); // Ayat al-Kursi, Al-Baqarah 2:255
        // Morning / evening adhkar: each dhikr is its own notification (2 hours apart): mq1 Ayat al-Kursi 2:255, mq2 Al-Ikhlas 112:1-4, mq3 Al-Falaq 113:1-5, mq4 An-Nas 114:1-6
        CLIPS.put("mq1", new String[]{ BASE + "262.mp3" });
        CLIPS.put("mq2", new String[]{ BASE + "6222.mp3", BASE + "6223.mp3", BASE + "6224.mp3", BASE + "6225.mp3" });
        CLIPS.put("mq3", new String[]{ BASE + "6226.mp3", BASE + "6227.mp3", BASE + "6228.mp3", BASE + "6229.mp3", BASE + "6230.mp3" });
        CLIPS.put("mq4", new String[]{ BASE + "6231.mp3", BASE + "6232.mp3", BASE + "6233.mp3", BASE + "6234.mp3", BASE + "6235.mp3", BASE + "6236.mp3" });
        // Non-Quran adhkar: the hisnmuslim.com recordings of Hisn al-Muslim, used only where the recording's text matches this app's
        // dhikr word for word after removing diacritics, brackets and repeat notes. Ids map to Hisn al-Muslim item numbers:
        // m5/e5 Sid al-Istighfar 79, m6/e6 Raditu billah 87, m8/e8 Hasbiyallah 83, m9/e9 Bismillah alladhi 86,
        // m12/e12 Ya Hayyu Ya Qayyum 88, m17/e16 Al-'Afwa wal-'Afiyah 82, s1 dua of sleeping 105.
        CLIPS.put("m5", new String[]{ HISN + "79.mp3" });
        CLIPS.put("e5", new String[]{ HISN + "79.mp3" });
        CLIPS.put("m6", new String[]{ HISN + "87.mp3" });
        CLIPS.put("e6", new String[]{ HISN + "87.mp3" });
        CLIPS.put("m8", new String[]{ HISN + "83.mp3" });
        CLIPS.put("e8", new String[]{ HISN + "83.mp3" });
        CLIPS.put("m9", new String[]{ HISN + "86.mp3" });
        CLIPS.put("e9", new String[]{ HISN + "86.mp3" });
        CLIPS.put("m12", new String[]{ HISN + "88.mp3" });
        CLIPS.put("e12", new String[]{ HISN + "88.mp3" });
        CLIPS.put("m17", new String[]{ HISN + "82.mp3" });
        CLIPS.put("e16", new String[]{ HISN + "82.mp3" });
        // The rest of the morning/evening adhkar, same reciter (Hamad Al-Duraihim) and the same Hisn al-Muslim numbering:
        // m7/e7 dua of the shahada 80, m10 dua of the morning 78, m11/e11 al-'Afw wal-'Afiyah 84, m13 knowledge and provision 95,
        // m14/e13 Subhan Allahi wa bihamdih 91, m15 subhna wa asbahal-mulk 77, m16/e15 shukr an-ni'mah 81, m18/e17 Fatir as-samawat 85,
        // m19 asbahna 'ala fitrat al-islam 90, m20 Subhan Allahi wa bihamdihi 'adada khalqih 94, m21 la ilaha illa Allah wahdah 93,
        // e19 a'udhu bi kalimat Allah 97, e10 the evening sentence cut out of 78.  (The site records the morning wording only; e7, e14, e15 and e18 are cut from Mishary Alafasy's evening recitation instead.)
        CLIPS.put("m7", new String[]{ HISN + "80.mp3" });
        CLIPS.put("m10", new String[]{ HOSTED + "adhkar-m10.mp3" });
        CLIPS.put("m11", new String[]{ HISN + "84.mp3" });
        CLIPS.put("e11", new String[]{ HISN + "84.mp3" });
        CLIPS.put("m13", new String[]{ HISN + "95.mp3" });
        CLIPS.put("m14", new String[]{ HISN + "91.mp3" });
        CLIPS.put("e13", new String[]{ HISN + "91.mp3" });
        CLIPS.put("m15", new String[]{ HOSTED + "adhkar-m15.mp3" });
        CLIPS.put("m16", new String[]{ HISN + "81.mp3" });
        CLIPS.put("m18", new String[]{ HISN + "85.mp3" });
        CLIPS.put("e17", new String[]{ HISN + "85.mp3" });
        CLIPS.put("m19", new String[]{ HISN + "90.mp3" });
        CLIPS.put("m20", new String[]{ HISN + "94.mp3" });
        CLIPS.put("m21", new String[]{ HISN + "93.mp3" });
        CLIPS.put("e19", new String[]{ HISN + "97.mp3" });
        CLIPS.put("e10", new String[]{ HOSTED + "adhkar-e10.mp3" });
        // The evening wording of the four dhikr the Hisn al-Muslim recordings only have in the morning form: cut from Mishary Alafasy's
        // full "أذكار المساء" recitation (islamhouse, 1434 edition) at the exact start and end of each dhikr, and checked by transcription.
        CLIPS.put("e7", new String[]{ HOSTED + "adhkar-e7.mp3" });
        CLIPS.put("e14", new String[]{ HOSTED + "adhkar-e14.mp3" });
        CLIPS.put("e15", new String[]{ HOSTED + "adhkar-e15.mp3" });
        CLIPS.put("e18", new String[]{ HOSTED + "adhkar-e18.mp3" });
        CLIPS.put("s1", new String[]{ HISN + "105.mp3" });
    }

    private static final AtomicBoolean running = new AtomicBoolean(false);
    private static final long MIN_BYTES = 8 * 1024L;

    private static File dir(Context c) {
        File d = new File(c.getApplicationContext().getFilesDir(), "adhkar_audio");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static File fileOf(Context c, String did, int i) { return new File(dir(c), did + "_" + i + ".mp3"); }

    /** The cached clips of this dhikr in playing order, or null when it has no recording or one of its clips is not downloaded yet. */
    static List<File> files(Context c, String did) {
        if (did == null || did.isEmpty()) return null;
        String[] urls = CLIPS.get(did);
        if (urls == null) return null;
        ArrayList<File> out = new ArrayList<>();
        for (int i = 0; i < urls.length; i++) {
            File f = fileOf(c, did, i);
            if (!f.isFile() || f.length() < MIN_BYTES) return null;
            out.add(f);
        }
        return out;
    }

    /** A clip that would not play is removed so the next prefetch downloads it again. */
    static void discard(Context c, String did) {
        String[] urls = CLIPS.get(did);
        if (urls == null) return;
        for (int i = 0; i < urls.length; i++) { try { fileOf(c, did, i).delete(); } catch (Exception ignored) { } }
    }

    private static final Object LOCK = new Object();
    private static volatile String lastErr = "";
    private static volatile long lastTry = 0;

    /** {clips ready, clips total} over every dhikr that has a recording. */
    static int[] counts(Context c) {
        int have = 0, total = 0;
        for (Map.Entry<String, String[]> e : CLIPS.entrySet()) {
            for (int i = 0; i < e.getValue().length; i++) {
                total++;
                File f = fileOf(c.getApplicationContext(), e.getKey(), i);
                if (f.isFile() && f.length() >= MIN_BYTES) have++;
            }
        }
        return new int[] { have, total };
    }

    static String lastError() { return lastErr; }

    /** Downloads every missing clip (blocking). Each clip is retried a few times, because the phone's network is often not ready yet right after the app opens. */
    private static void fetchAll(Context app) {
        synchronized (LOCK) {
            lastTry = System.currentTimeMillis();
            for (Map.Entry<String, String[]> e : CLIPS.entrySet()) {
                String[] urls = e.getValue();
                for (int i = 0; i < urls.length; i++) {
                    File f = fileOf(app, e.getKey(), i);
                    if (f.isFile() && f.length() >= MIN_BYTES) continue;
                    boolean ok = false;
                    for (int a = 0; a < 3 && !ok; a++) {
                        ok = download(urls[i], f);
                        if (!ok && a < 2) { try { Thread.sleep(4000L * (a + 1)); } catch (InterruptedException ie) { return; } }
                    }
                    if (!ok) Diag.log(app, "ADHKAR_AUDIO_ERR", "download failed " + e.getKey() + "#" + i + " (" + lastErr + ")");
                    else { lastErr = ""; Diag.log(app, "ADHKAR_AUDIO_OK", "cached " + e.getKey() + "#" + i); }
                }
            }
        }
    }

    private static boolean anyMissing(Context app) {
        for (String did : CLIPS.keySet()) if (files(app, did) == null) return true;
        return false;
    }

    /** Downloads every missing clip in the background (a few MB at most). Safe to call often; failures are retried next time. */
    static void prefetch(Context c) {
        final Context app = c.getApplicationContext();
        if (!anyMissing(app) || !running.compareAndSet(false, true)) return;
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                try { fetchAll(app); } catch (Throwable ignored) { } finally { running.set(false); }
            }
        }, "adhkar-audio");
        t.setDaemon(true);
        t.start();
    }

    /** For the periodic guard: when clips are still missing, tries again at most every 30 minutes (the page's one-off attempt may have run without internet). */
    static void prefetchIfDue(Context c) {
        Context app = c.getApplicationContext();
        if (anyMissing(app) && System.currentTimeMillis() - lastTry > 30 * 60 * 1000L) prefetch(app);
    }

    /** Blocking download for the "download now" button; returns the counts afterwards. */
    static int[] prefetchSync(Context c) {
        Context app = c.getApplicationContext();
        if (anyMissing(app)) {
            if (running.compareAndSet(false, true)) { try { fetchAll(app); } finally { running.set(false); } }
            else synchronized (LOCK) { /* a background download is running: wait for it */ }
        }
        return counts(app);
    }

    private static boolean download(String url, File dest) {
        HttpURLConnection h = null;
        File tmp = new File(dest.getPath() + ".part");
        try {
            h = (HttpURLConnection) new URL(url).openConnection();
            h.setConnectTimeout(10000);
            h.setReadTimeout(15000);
            h.setInstanceFollowRedirects(true);
            h.setRequestProperty("User-Agent", "RafiqMuslim/1.0 (Android)");
            int code = h.getResponseCode();
            if (code != 200) { lastErr = "http " + code; return false; }
            InputStream in = h.getInputStream();
            FileOutputStream out = new FileOutputStream(tmp);
            try {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            } finally { try { out.close(); } catch (Exception ignored) { } try { in.close(); } catch (Exception ignored) { } }
            if (tmp.length() < MIN_BYTES) { tmp.delete(); lastErr = "small file"; return false; }
            if (dest.exists()) dest.delete();
            return tmp.renameTo(dest);
        } catch (Exception e) {
            lastErr = e.getClass().getSimpleName();
            try { tmp.delete(); } catch (Exception ignored) { }
            return false;
        } finally { if (h != null) h.disconnect(); }
    }
}
