package app.rafiq.muslim;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.StatFs;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.Locale;

/** Builds the data a styled widget needs from the app's synced snapshot and from the phone itself. Never throws. */
final class WxCollect {
    private static Typeface plex, plexB, amiri, amiriB, serif, serifB;

    static WxRender.Fonts fonts(final Context c) {
        return new WxRender.Fonts() {
            @Override public Typeface get(String key) {
                try {
                    switch (key) {
                        case "plex": if (plex == null) plex = Typeface.createFromAsset(c.getAssets(), "www/fonts/IBMPlexSansArabic-Medium.ttf"); return plex;
                        case "plexb": if (plexB == null) plexB = Typeface.createFromAsset(c.getAssets(), "www/fonts/IBMPlexSansArabic-Bold.ttf"); return plexB;
                        case "amiri": if (amiri == null) amiri = Typeface.createFromAsset(c.getAssets(), "www/fonts/Amiri-Regular.ttf"); return amiri;
                        case "amirib": if (amiriB == null) amiriB = Typeface.createFromAsset(c.getAssets(), "www/fonts/Amiri-Bold.ttf"); return amiriB;
                        case "serifb": if (serifB == null) serifB = Typeface.createFromAsset(c.getAssets(), "www/fonts/ScheherazadeNew-Bold.ttf"); return serifB;
                        case "serif": if (serif == null) serif = Typeface.createFromAsset(c.getAssets(), "www/fonts/ScheherazadeNew-Regular.ttf"); return serif;
                        case "light": return Typeface.createFromAsset(c.getAssets(), "www/fonts/IBMPlexSansArabic-Light.ttf");
                        case "lightb": return Typeface.createFromAsset(c.getAssets(), "www/fonts/IBMPlexSansArabic-Medium.ttf");
                        case "semi": return Typeface.createFromAsset(c.getAssets(), "www/fonts/IBMPlexSansArabic-SemiBold.ttf");
                        case "semib": return Typeface.createFromAsset(c.getAssets(), "www/fonts/IBMPlexSansArabic-Bold.ttf");
                        default: if (plex == null) plex = Typeface.createFromAsset(c.getAssets(), "www/fonts/IBMPlexSansArabic-Medium.ttf"); return plex;
                    }
                } catch (Exception e) { return Typeface.DEFAULT; }
            }
        };
    }

    /** realData=false -> sample values (gallery / settings preview before the app has a location). */
    static WxData collect(Context c, WxCfg cfg, boolean preview) {
        WxData d = new WxData();
        d.now = TrueTime.now(c);
        try {
            JSONObject s = WidgetData.snap(c);
            d.hoff = s.optInt("hoff", 0);
            d.appLang = s.optString("lang", "ar");
            prayer(c, d, s);
            if (!d.hasPrayer && preview) {
                WxData sm = WxData.sample(d.now);
                d.hasPrayer = true; d.pname = sm.pname; d.plab = sm.plab; d.pat = sm.pat; d.next = sm.next; d.nextAt = sm.nextAt; d.prevAt = sm.prevAt;
            }
            JSONObject dk = WidgetData.adhkarNow(c);
            if (dk != null) { d.dhikr = dk.optString("t"); d.dhikrSrc = dk.optString("s"); }
            JSONObject q = s.optJSONObject("quran");
            if (q != null) { d.aya = q.optString("t"); d.ayaSrc = q.optString("sn") + " " + q.optInt("a"); }
            JSONArray had = s.optJSONArray("had");
            if (had != null && had.length() > 0) {
                int idx = (int) ((java.time.LocalDate.now().toEpochDay() % had.length() + had.length()) % had.length());
                JSONObject h = had.optJSONObject(idx);
                if (h != null) { d.hadith = h.optString("t"); d.hadithSrc = h.optString("s"); }
            }
            if (preview) { WxData sm = WxData.sample(d.now); if (d.dhikr.isEmpty()) { d.dhikr = sm.dhikr; d.dhikrSrc = sm.dhikrSrc; } if (d.aya.isEmpty()) { d.aya = sm.aya; d.ayaSrc = sm.ayaSrc; } if (d.hadith.isEmpty()) { d.hadith = sm.hadith; d.hadithSrc = sm.hadithSrc; } }
        } catch (Exception e) { Diag.log(c, "WX_DATA", String.valueOf(e)); }
        try { extras(c, d, preview); } catch (Exception e) { Diag.log(c, "WX_EXTRA", String.valueOf(e)); }
        if ("media_cover".equals(cfg.style)) { try { media(c, d, cfg, preview); } catch (Throwable e) { Diag.log(c, "WX_MEDIA", String.valueOf(e)); } }
        if ("net_usage".equals(cfg.style)) { try { NetUsage.fill(c, d, cfg, preview); } catch (Throwable e) { Diag.log(c, "WX_NET", String.valueOf(e)); } }
        try { system(c, d); } catch (Exception e) { Diag.log(c, "WX_SYS", String.valueOf(e)); }
        return d;
    }

    /** Weather, tasbeeh, tilawa remote and last Quran position: the same stored values the classic widgets read. */
    private static void extras(Context c, WxData d, boolean preview) {
        android.content.SharedPreferences p = WidgetData.prefs(c);
        JSONObject s = WidgetData.snap(c);
        boolean ar = !"en".equals(d.appLang);
        if (p.getLong("wx_ts", 0) > 0) {
            d.wxHas = true; d.wxTemp = Math.round(p.getFloat("wx_t", 0)); d.wxCode = p.getInt("wx_c", 0);
            d.wxLabel = WidgetData.weatherLabel(c, d.wxCode);
        }
        d.wxCity = WidgetData.locName(c);
        String tn = p.getString("tb_name", "");
        d.tbName = tn;
        d.tbCount = p.getInt("tb_count", 0);
        d.tbTarget = Math.max(1, p.getInt("tb_target", 33));
        d.tbToday = WidgetData.todayKey().equals(p.getString("tb_day", "")) ? p.getInt("tb_today", 0) : 0;
        JSONObject tl = s.optJSONObject("tl");
        String st = p.getString("tl_state", "idle");
        d.tlPlaying = "play".equals(st) || "load".equals(st);
        if (tl != null && !tl.optString("server").isEmpty()) {
            d.tlTitle = "سورة " + WidgetData.tlSurahName(c, WidgetData.tlCur(c));
            d.tlSub = "load".equals(st) ? "جارٍ التحميل…" : ("err".equals(st) ? "تعذّر التشغيل، تحقق من الاتصال" : tl.optString("r"));
        }
        JSONObject q = s.optJSONObject("quran");
        if (q != null && !q.optString("t").isEmpty()) {
            d.qKursi = q.optBoolean("kursi", false);
            d.qRef = ar ? "سورة " + q.optString("sn") + " · الآية " + q.optInt("a") : q.optString("sn") + " " + q.optInt("a");
        }
        if (preview) {
            WxData sm = WxData.sample(d.now);
            if (!d.wxHas) { d.wxHas = true; d.wxTemp = sm.wxTemp; d.wxCode = sm.wxCode; d.wxLabel = sm.wxLabel; }
            if (d.wxCity.isEmpty()) d.wxCity = sm.wxCity;
            if (d.tbName.isEmpty()) { d.tbName = sm.tbName; d.tbCount = sm.tbCount; d.tbToday = sm.tbToday; }
            if (d.tlTitle.isEmpty()) { d.tlTitle = sm.tlTitle; d.tlSub = sm.tlSub; }
            if (d.qRef.isEmpty()) d.qRef = sm.qRef;
        }
    }

    /** The track playing on the phone (or the last one, when the widget keeps it). The preview shows illustrative values when nothing plays. */
    private static void media(Context c, WxData d, WxCfg cfg, boolean preview) {
        d.mAccess = MediaNow.listenerOn(c);
        MediaNow.Snap s = MediaNow.snap(c, cfg.mKeep);
        if (s != null && s.has()) { d.mHas = true; d.mTitle = s.title; d.mArtist = s.artist; d.mArt = s.art; d.mPlaying = s.playing; d.mNew = s.fresh && cfg.mVoice; d.mVoice = s.voice; }
        else if (preview) { d.mHas = true; d.mSample = true; d.mPlaying = true; }
    }

    private static void prayer(Context c, WxData d, JSONObject snap) {
        JSONObject nx = WidgetData.nextPrayer(c, d.now);
        if (nx == null) return;
        JSONObject day = WidgetData.dayFor(c, nx.optLong("at"));
        if (day == null) return;
        JSONArray at = day.optJSONArray("at"), l = day.optJSONArray("l");
        if (at == null || at.length() < 5) return;
        int[] map = {0, -1, 1, 2, 3, 4};
        for (int i = 0; i < 6; i++) {
            if (map[i] >= 0) { d.pat[i] = at.optLong(map[i]); d.plab[i] = l == null ? "" : l.optString(map[i], ""); }
            else { d.pat[i] = day.optLong("sr", 0); d.plab[i] = day.optString("srl", "--:--"); }
        }
        JSONArray names = snap.optJSONArray("names");
        if (names != null && names.length() >= 6) for (int i = 0; i < 6; i++) d.pname[i] = names.optString(i, d.pname[i]);
        d.next = 6;
        for (int i = 0; i < 6; i++) if (d.pat[i] > d.now) { d.next = i; break; }
        if (d.next == 6) return;
        d.nextAt = d.pat[d.next];
        long prev = 0;
        for (int j = d.next - 1; j >= 0 && prev <= 0; j--) prev = d.pat[j]; // sunrise may be missing in an older snapshot
        d.prevAt = prev > 0 ? prev : d.nextAt - 4L * 3600000L;
        d.hasPrayer = true;
    }

    private static void system(Context c, WxData d) {
        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b != null) {
            int lv = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), sc = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (lv >= 0 && sc > 0) d.battery = Math.round(lv * 100f / sc);
        }
        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        long total = fs.getTotalBytes(), free = fs.getAvailableBytes();
        if (total > 0) { d.storagePct = Math.round((total - free) * 100f / total); d.storageFree = String.format(Locale.US, "%.1fGB", free / 1e9); }
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null) {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            if (mi.totalMem > 0) { d.ramPct = Math.round((mi.totalMem - mi.availMem) * 100f / mi.totalMem); d.ramFree = String.format(Locale.US, "%.1fGB", mi.availMem / 1e9); }
        }
    }

    private static Bitmap pvBmp; private static String pvKey = "";   // last decoded photo of the in-app preview (so each redraw does not decode the file again)

    static Bitmap photo(Context c, String name, int wPx, int hPx, float zoom, boolean preview) {
        if (!preview) return photo(c, name, wPx, hPx, zoom);
        if (name == null || name.isEmpty()) return null;
        try {
            File f = new File(WxStore.imgDir(c), name);
            if (!f.exists()) return null;
            String key = name + "|" + f.lastModified() + "|" + wPx + "x" + hPx + "|" + Math.round(zoom * 100);
            synchronized (WxCollect.class) { if (pvBmp != null && !pvBmp.isRecycled() && key.equals(pvKey)) return pvBmp; }
            Bitmap b = photo(c, name, wPx, hPx, zoom);
            if (b != null && (long) b.getWidth() * b.getHeight() <= 4_000_000L) synchronized (WxCollect.class) { pvBmp = b; pvKey = key; }
            return b;
        } catch (Throwable t) { return null; }
    }

    static Bitmap photo(Context c, String name, int wPx, int hPx, float zoom) {
        if (name == null || name.isEmpty()) return null;
        try {
            File f = new File(WxStore.imgDir(c), name);
            if (!f.exists()) return null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), o);
            int sample = 1;
            float z = Math.max(1f, zoom);
            while (o.outWidth / (sample * 2) >= wPx * z && o.outHeight / (sample * 2) >= hPx * z) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            return BitmapFactory.decodeFile(f.getPath(), o2);
        } catch (Throwable t) { return null; }
    }

    /** Full render used by both the widget and the in-app preview. */
    static Bitmap render(Context c, JSONObject cfgJson, int wPx, int hPx, boolean preview) { return render(c, cfgJson, wPx, hPx, preview, 0f); }

    /** pxPerDp = real pixels per dp of the bitmap (0 = unknown, e.g. the in-app preview). */
    static Bitmap render(Context c, JSONObject cfgJson, int wPx, int hPx, boolean preview, float pxPerDp) {
        WxCfg cfg = WxStore.toCfg(cfgJson);
        WxData d = collect(c, cfg, preview);
        d.dp = pxPerDp;
        if ("photo".equals(cfg.style)) d.photo = photo(c, cfg.img, wPx, hPx, cfg.imgZ / 100f, preview);
        return WxRender.render(cfg, d, fonts(c), wPx, hPx);
    }
}
