package app.rafiq.muslim;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.Calendar;
import java.util.Locale;

/**
 * Home-screen widgets do not own any data logic: the web app (the single source of truth for prayer times, hijri date,
 * adhkar, tasbeeh, last Quran position, tilawa selection) pushes ONE snapshot through the bridge ("widgetSync") and the
 * widgets only render it. Prayer times, hijri dates and the adhkar list cover the next ~30 days, so widgets keep
 * working correctly while the app is closed. Only the values a widget itself changes (tasbeeh taps, adhkar "next",
 * tilawa selection/state, weather cache) are stored natively, and tasbeeh taps are handed back to the app via "widgetPull".
 */
public class WidgetData {
    static final String PREFS = "widget_prefs";
    static final String K_SNAP = "snap";

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static JSONObject snap(Context c) {
        try { return new JSONObject(prefs(c).getString(K_SNAP, "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    /** Stores the snapshot; native-owned counters are only overwritten when no widget tap is waiting for the app. */
    static void save(Context c, JSONObject s) {
        try { // the reciter list only exists after the user opened "روضة التلاوة": keep the last known selection until the app sends a new one
            if (!s.has("tl")) { JSONObject old = snap(c).optJSONObject("tl"); if (old != null) s.put("tl", old); }
        } catch (Exception ignored) { }
        SharedPreferences.Editor ed = prefs(c).edit().putString(K_SNAP, s.toString());
        JSONObject tb = s.optJSONObject("tasbeeh");
        if (tb != null && prefs(c).getInt("tb_delta", 0) == 0) {
            ed.putInt("tb_count", tb.optInt("count", 0)).putInt("tb_target", Math.max(1, tb.optInt("target", 33)))
              .putString("tb_name", tb.optString("n", "")).putInt("tb_today", tb.optInt("today", 0)).putString("tb_day", tb.optString("day", ""));
        }
        JSONObject tl = s.optJSONObject("tl");
        if (tl != null) {
            int pushed = tl.optInt("sid", 1);
            if (pushed != prefs(c).getInt("tl_pushed", -1)) ed.putInt("tl_pushed", pushed).putInt("tl_cur", pushed); // the user picked another surah inside the app
        }
        ed.apply();
    }

    static String style(Context c) {
        String s = snap(c).optString("style", "soft");
        return ("square".equals(s) || "circle".equals(s)) ? s : "soft";
    }

    /** Glass opacity chosen in the app: 0 clear, 1 medium (default), 2 dense. */
    static int glass(Context c) { return Math.max(0, Math.min(2, snap(c).optInt("gl", 1))); }

    /** Widget colour: 0 emerald glass (default), 1 black, 2 white, 3 clear (glass edges only). */
    static int theme(Context c) { return Math.max(0, Math.min(3, snap(c).optInt("th", 0))); }

    /** Text colour: 0 automatic, 1 light, 2 dark. */
    static int textMode(Context c) { return Math.max(0, Math.min(2, snap(c).optInt("tx", 0))); }

    static boolean hasSnapshot(Context c) { return snap(c).length() > 0; }

    // ---------- date helpers ----------
    static String todayKey() {
        Calendar k = Calendar.getInstance();
        return String.format(Locale.US, "%04d-%02d-%02d", k.get(Calendar.YEAR), k.get(Calendar.MONTH) + 1, k.get(Calendar.DAY_OF_MONTH));
    }

    // ---------- prayer ----------
    /** Next prayer after {@code after}: {i (0..4), at, l (label formatted by the app), n (name)} or null. */
    static JSONObject nextPrayer(Context c, long after) {
        JSONObject s = snap(c);
        JSONArray days = s.optJSONArray("times"), names = s.optJSONArray("names");
        if (days == null) return null;
        long best = Long.MAX_VALUE; JSONObject out = null;
        for (int d = 0; d < days.length(); d++) {
            JSONObject day = days.optJSONObject(d);
            if (day == null) continue;
            JSONArray at = day.optJSONArray("at"), l = day.optJSONArray("l");
            if (at == null) continue;
            for (int i = 0; i < at.length(); i++) {
                long t = at.optLong(i);
                if (t > after && t < best) {
                    best = t;
                    try {
                        out = new JSONObject().put("i", i).put("at", t).put("l", l == null ? "" : l.optString(i, ""))
                                .put("n", names == null ? "" : names.optString(i, ""));
                    } catch (Exception ignored) { }
                }
            }
        }
        return out;
    }

    /** The five labels/names of the day that contains {@code now}'s next prayer (so after Isha the list shows tomorrow). */
    static JSONObject dayFor(Context c, long next) {
        JSONArray days = snap(c).optJSONArray("times");
        if (days == null) return null;
        for (int d = 0; d < days.length(); d++) {
            JSONObject day = days.optJSONObject(d);
            JSONArray at = day == null ? null : day.optJSONArray("at");
            if (at == null) continue;
            for (int i = 0; i < at.length(); i++) if (at.optLong(i) == next) return day;
        }
        return null;
    }

    static String locName(Context c) {
        JSONObject l = snap(c).optJSONObject("loc");
        return l == null ? "" : l.optString("name", "");
    }

    // ---------- hijri ----------
    static String hijriToday(Context c) {
        JSONArray a = snap(c).optJSONArray("hijri");
        if (a == null) return "";
        String k = todayKey();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && k.equals(o.optString("d"))) return o.optString("s", "");
        }
        return "";
    }

    // ---------- adhkar (same hourly rotation formula as the app's own "dhikr of the hour") ----------
    static int adhkarIndex(int len) {
        Calendar k = Calendar.getInstance();
        long day = LocalDate.of(k.get(Calendar.YEAR), k.get(Calendar.MONTH) + 1, k.get(Calendar.DAY_OF_MONTH)).toEpochDay();
        return (int) (((day * 3 + k.get(Calendar.HOUR_OF_DAY)) % len + len) % len);
    }

    /** Current dhikr {t,s}; the widget's "next" button adds an offset that is reset at the next hour. */
    static JSONObject adhkarNow(Context c) {
        JSONArray a = snap(c).optJSONArray("adhkar");
        if (a == null || a.length() == 0) return null;
        SharedPreferences p = prefs(c);
        Calendar k = Calendar.getInstance();
        int hourKey = k.get(Calendar.DAY_OF_YEAR) * 24 + k.get(Calendar.HOUR_OF_DAY);
        if (p.getInt("ad_hk", -1) != hourKey) p.edit().putInt("ad_hk", hourKey).putInt("ad_off", 0).apply();
        int idx = (adhkarIndex(a.length()) + p.getInt("ad_off", 0)) % a.length();
        return a.optJSONObject(idx);
    }

    static void adhkarNext(Context c) {
        SharedPreferences p = prefs(c);
        adhkarNow(c); // makes sure the hour key is current
        p.edit().putInt("ad_off", p.getInt("ad_off", 0) + 1).apply();
    }

    // ---------- tasbeeh (native-owned while taps are pending; see pull()) ----------
    /** One tap on the widget. Mirrors the app: the counter wraps to 0 when the target is reached. */
    static void tasbeehTap(Context c) {
        SharedPreferences p = prefs(c);
        String day = todayKey();
        int today = day.equals(p.getString("tb_day", "")) ? p.getInt("tb_today", 0) : 0;
        int count = p.getInt("tb_count", 0) + 1, target = Math.max(1, p.getInt("tb_target", 33));
        if (count >= target) count = 0;
        p.edit().putInt("tb_count", count).putInt("tb_today", today + 1).putString("tb_day", day)
                .putInt("tb_delta", p.getInt("tb_delta", 0) + 1).apply();
    }

    static void tasbeehReset(Context c) {
        SharedPreferences p = prefs(c);
        p.edit().putInt("tb_count", 0).putInt("tb_reset", 1).apply();
    }

    /** Hands the taps made on the widget to the app (and clears them). */
    static JSONObject pull(Context c) {
        SharedPreferences p = prefs(c);
        JSONObject o = new JSONObject();
        try {
            o.put("tbDelta", p.getInt("tb_delta", 0)).put("tbCount", p.getInt("tb_count", 0))
             .put("tbDay", p.getString("tb_day", todayKey())).put("tbReset", p.getInt("tb_reset", 0));
        } catch (Exception ignored) { }
        p.edit().putInt("tb_delta", 0).putInt("tb_reset", 0).apply();
        return o;
    }

    // ---------- weather cache (filled by WeatherWorker) ----------
    static String weatherLabel(Context c, int code) {
        JSONObject w = snap(c).optJSONObject("wx");
        JSONObject l = w == null ? null : w.optJSONObject("labels");
        return l == null ? "" : l.optString(String.valueOf(code), "");
    }

    // ---------- tilawa ----------
    static int tlCur(Context c) { return prefs(c).getInt("tl_cur", snap(c).optJSONObject("tl") == null ? 1 : snap(c).optJSONObject("tl").optInt("sid", 1)); }

    static String tlSurahName(Context c, int id) {
        JSONObject tl = snap(c).optJSONObject("tl");
        JSONArray n = tl == null ? null : tl.optJSONArray("names");
        return n == null ? "" : n.optString(id - 1, "");
    }

    /** Next/previous surah that this reciter really has (the app pushes the available list; null = all 114). */
    static int tlStep(Context c, int from, int dir) {
        JSONObject tl = snap(c).optJSONObject("tl");
        JSONArray list = tl == null ? null : tl.optJSONArray("list");
        int max = 114;
        for (int s = from + dir; s >= 1 && s <= max; s += dir) {
            if (list == null || list.length() == 0) return s;
            for (int i = 0; i < list.length(); i++) if (list.optInt(i) == s) return s;
        }
        return from;
    }

    static String tlUrl(Context c, int id) {
        JSONObject tl = snap(c).optJSONObject("tl");
        String server = tl == null ? "" : tl.optString("server", "");
        if (server.isEmpty()) return "";
        if (!server.endsWith("/")) server += "/";
        return server + String.format(Locale.US, "%03d", id) + ".mp3";
    }
}
