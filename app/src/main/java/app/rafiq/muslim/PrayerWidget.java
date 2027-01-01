package app.rafiq.muslim;

import android.content.Context;
import android.os.SystemClock;
import android.util.SizeF;
import android.widget.RemoteViews;

import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONObject;

/** Next prayer with a live countdown (Chronometer, no polling) and, when wide enough, today's five times. */
public class PrayerWidget extends WidgetBase {
    static final int[] NAME = {R.id.n0, R.id.n1, R.id.n2, R.id.n3}, TIME = {R.id.t0, R.id.t1, R.id.t2, R.id.t3}, COL = {R.id.c0, R.id.c1, R.id.c2, R.id.c3};

    @Override SizeF[] sizes() { return new SizeF[]{new SizeF(110, 110), new SizeF(250, 104)}; }

    @Override RemoteViews build(Context c, int w, int h) {
        boolean wide = w >= 250 && h >= 104;
        RemoteViews rv = new RemoteViews(c.getPackageName(), wide ? R.layout.widget_prayer_m : R.layout.widget_prayer_s);
        WidgetUpdater.style(c, rv, R.id.wroot, w, h, wide ? 8 : 10);
        WidgetUpdater.Pal pl = WidgetUpdater.pal(c);
        rv.setTextColor(R.id.p_label, pl.muted);
        WidgetUpdater.head(rv, pl, 0);
        rv.setTextColor(R.id.p_name, pl.text);
        rv.setTextColor(R.id.p_time, pl.accent);
        rv.setTextColor(R.id.p_count, pl.text);
        rv.setInt(R.id.p_count, "setBackgroundResource", pl.chip);
        if (wide) rv.setInt(R.id.p_div, "setBackgroundColor", pl.divider);
        long now = TrueTime.now(c);
        JSONObject nx = WidgetData.nextPrayer(c, now);
        if (nx == null) {
            rv.setTextViewText(R.id.p_label, "مواقيت الصلاة");
            rv.setTextViewText(R.id.p_name, "افتح التطبيق");
            rv.setTextViewText(R.id.p_time, "لتحديد موقعك");
            rv.setViewVisibility(R.id.p_count, android.view.View.GONE);
        } else {
            rv.setTextViewText(R.id.p_label, wide && !WidgetData.locName(c).isEmpty() ? "الصلاة القادمة · " + WidgetData.locName(c) : "الصلاة القادمة");
            rv.setTextViewText(R.id.p_name, nx.optString("n"));
            rv.setTextViewText(R.id.p_time, nx.optString("l"));
            rv.setViewVisibility(R.id.p_count, android.view.View.VISIBLE);
            rv.setChronometer(R.id.p_count, SystemClock.elapsedRealtime() + (nx.optLong("at") - now), null, true);
            rv.setChronometerCountDown(R.id.p_count, true);
            if (wide) {
                // the four prayers that follow the next one (rolls over to tomorrow after Isha)
                java.util.List<JSONObject> up = upcoming(c, nx.optLong("at"), 4);
                for (int i = 0; i < 4; i++) {
                    JSONObject u = i < up.size() ? up.get(i) : null;
                    rv.setTextViewText(NAME[i], u == null ? "" : u.optString("n"));
                    rv.setTextViewText(TIME[i], u == null ? "--" : u.optString("l"));
                    rv.setTextColor(NAME[i], pl.muted);
                    rv.setTextColor(TIME[i], pl.text);
                    rv.setInt(COL[i], "setBackgroundResource", R.drawable.wchip_off);
                }
            }
        }
        if (wide) fillWeather(c, rv, pl);
        rv.setOnClickPendingIntent(R.id.wroot, WidgetUpdater.open(c, 101, "pray"));
        return rv;
    }

    /** Android 15+ widget picker: publishes the real widget (live countdown, today's times) as its generated preview. Called by reflection so the build needs no newer SDK; silently ignored elsewhere. */
    static void publishPreview(Context c) {
        if (android.os.Build.VERSION.SDK_INT < 35) return;
        try {
            if (WidgetData.nextPrayer(c, TrueTime.now(c)) == null) return;
            android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(c);
            RemoteViews rv = new PrayerWidget().build(c, 250, 110);
            java.lang.reflect.Method me = android.appwidget.AppWidgetManager.class.getMethod("setWidgetPreview", android.content.ComponentName.class, int.class, RemoteViews.class);
            me.invoke(m, new android.content.ComponentName(c, PrayerWidget.class), 1 /* WIDGET_CATEGORY_HOME_SCREEN */, rv);
        } catch (Throwable ignored) { }
    }

    /** The {@code count} prayers after the one at {@code after}, in time order (from the app's 30-day snapshot). */
    static java.util.List<JSONObject> upcoming(Context c, long after, int count) {
        java.util.List<JSONObject> out = new java.util.ArrayList<>();
        JSONObject sn = WidgetData.snap(c);
        JSONArray days = sn.optJSONArray("times"), names = sn.optJSONArray("names");
        if (days == null) return out;
        java.util.List<long[]> all = new java.util.ArrayList<>(); // {time, dayIndex, prayerIndex}
        for (int d = 0; d < days.length(); d++) {
            JSONObject day = days.optJSONObject(d);
            JSONArray at = day == null ? null : day.optJSONArray("at");
            if (at == null) continue;
            for (int i = 0; i < at.length(); i++) if (at.optLong(i) > after) all.add(new long[]{at.optLong(i), d, i});
        }
        java.util.Collections.sort(all, (x, y) -> Long.compare(x[0], y[0]));
        for (int k = 0; k < all.size() && out.size() < count; k++) {
            long[] e = all.get(k);
            JSONArray l = days.optJSONObject((int) e[1]).optJSONArray("l");
            try { out.add(new JSONObject().put("n", names == null ? "" : names.optString((int) e[2], "")).put("l", l == null ? "" : l.optString((int) e[2], ""))); } catch (Exception ignored) { }
        }
        return out;
    }

    /** Current temperature + condition (same cached values as the weather widget); hidden until the first fetch succeeds. */
    static void fillWeather(Context c, RemoteViews rv, WidgetUpdater.Pal pl) {
        android.content.SharedPreferences p = WidgetData.prefs(c);
        long ts = p.getLong("wx_ts", 0);
        if (ts <= 0 || System.currentTimeMillis() - ts > 48 * 3600_000L) { rv.setViewVisibility(R.id.p_wx, android.view.View.GONE); return; }
        int code = p.getInt("wx_c", 0);
        rv.setViewVisibility(R.id.p_wx, android.view.View.VISIBLE);
        rv.setImageViewResource(R.id.p_wicon, WeatherWidget.iconRes(code));
        rv.setTextViewText(R.id.p_wtemp, Math.round(p.getFloat("wx_t", 0)) + "\u00B0");
        String lab = WidgetData.weatherLabel(c, code);
        rv.setTextViewText(R.id.p_wlabel, lab.isEmpty() ? " " : lab);
        rv.setTextColor(R.id.p_wtemp, pl.text);
        rv.setTextColor(R.id.p_wlabel, pl.muted);
    }

    @Override public void onEnabled(Context c) { super.onEnabled(c); WeatherWorker.schedulePeriodic(c); WeatherWorker.fetchNow(c); }
    @Override public void onDisabled(Context c) { super.onDisabled(c); WeatherWorker.cancelPeriodic(c); }
}
