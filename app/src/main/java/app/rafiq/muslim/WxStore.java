package app.rafiq.muslim;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Per-widget settings of the styled widgets (one JSON object per appWidgetId) + the queue of settings waiting for a pinned widget. */
public final class WxStore {
    static final String PREFS = "wx_prefs";
    static final String K_PENDING = "pending";

    static SharedPreferences p(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static synchronized JSONObject cfg(Context c, int id) {
        String s = p(c).getString("w" + id, null);
        if (s == null) return null;
        try { return new JSONObject(s); } catch (Exception e) { return null; }
    }

    static synchronized void put(Context c, int id, JSONObject o) { p(c).edit().putString("w" + id, o.toString()).apply(); }

    static synchronized void remove(Context c, int id) {
        JSONObject o = cfg(c, id);
        p(c).edit().remove("w" + id).apply();
        if (o != null && !o.optString("img").isEmpty()) { try { new java.io.File(imgDir(c), o.optString("img")).delete(); } catch (Exception ignored) { } }
    }

    /** Settings chosen in the app for the NEXT widget the launcher pins. Only the latest choice is kept (and only for a few
     *  minutes): a queue let stale choices - a double tap, or a system dialog that was cancelled - be handed to later widgets,
     *  so a new widget came out with an older style. */
    static final String K_PENDING_T = "pending_t";
    static final long PENDING_TTL_MS = 10L * 60L * 1000L;

    static synchronized void pushPending(Context c, JSONObject o) {
        try {
            p(c).edit().putString(K_PENDING, new JSONArray().put(o).toString()).putLong(K_PENDING_T, System.currentTimeMillis()).apply();
        } catch (Exception ignored) { }
    }

    static synchronized JSONObject popPending(Context c) {
        try {
            SharedPreferences sp = p(c);
            JSONArray a = new JSONArray(sp.getString(K_PENDING, "[]"));
            long t = sp.getLong(K_PENDING_T, 0L);
            sp.edit().remove(K_PENDING).remove(K_PENDING_T).apply(); // consumed (or stale): never hand it to a second widget
            if (a.length() == 0 || t <= 0L || System.currentTimeMillis() - t > PENDING_TTL_MS) return null;
            return a.getJSONObject(a.length() - 1);
        } catch (Exception e) { return null; }
    }

    static int[] liveIds(Context c) {
        try { return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, WxWidget.class)); } catch (Exception e) { return new int[0]; }
    }

    static boolean any(Context c) { return liveIds(c).length > 0; }

    static java.io.File imgDir(Context c) {
        java.io.File d = new java.io.File(c.getFilesDir(), "wx");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** JSON -> typed settings. Unknown / invalid values fall back to defaults inside WxCfg. */
    static WxCfg toCfg(JSONObject o) {
        Map<String, String> m = new HashMap<>();
        if (o != null) {
            Iterator<String> it = o.keys();
            while (it.hasNext()) { String k = it.next(); m.put(k, String.valueOf(o.opt(k))); }
        }
        return WxCfg.fromMap(m);
    }

    static boolean needsTick(Context c) {
        for (int id : liveIds(c)) { if (toCfg(cfg(c, id)).needsMinuteTick()) return true; }
        return false;
    }
}
