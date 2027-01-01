package app.rafiq.muslim;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import org.json.JSONObject;

import java.util.Calendar;

/** Shared helpers for all widgets: shape/size styling, click targets, refresh and the single "tick" alarm. */
public class WidgetUpdater {
    static final String ACTION_TICK = "app.rafiq.muslim.WIDGET_TICK";
    /** Glass backgrounds: [theme: emerald, black, white, clear][shape: soft, square, circle, pill][opacity: clear, medium, dense]. */
    static final int[][][] BG = {
        {{R.drawable.wbg_soft_0, R.drawable.wbg_soft_1, R.drawable.wbg_soft_2},
         {R.drawable.wbg_square_0, R.drawable.wbg_square_1, R.drawable.wbg_square_2},
         {R.drawable.wbg_circle_0, R.drawable.wbg_circle_1, R.drawable.wbg_circle_2},
         {R.drawable.wbg_pill_0, R.drawable.wbg_pill_1, R.drawable.wbg_pill_2}},
        {{R.drawable.wbgk_soft_0, R.drawable.wbgk_soft_1, R.drawable.wbgk_soft_2},
         {R.drawable.wbgk_square_0, R.drawable.wbgk_square_1, R.drawable.wbgk_square_2},
         {R.drawable.wbgk_circle_0, R.drawable.wbgk_circle_1, R.drawable.wbgk_circle_2},
         {R.drawable.wbgk_pill_0, R.drawable.wbgk_pill_1, R.drawable.wbgk_pill_2}},
        {{R.drawable.wbgw_soft_0, R.drawable.wbgw_soft_1, R.drawable.wbgw_soft_2},
         {R.drawable.wbgw_square_0, R.drawable.wbgw_square_1, R.drawable.wbgw_square_2},
         {R.drawable.wbgw_circle_0, R.drawable.wbgw_circle_1, R.drawable.wbgw_circle_2},
         {R.drawable.wbgw_pill_0, R.drawable.wbgw_pill_1, R.drawable.wbgw_pill_2}},
        {{R.drawable.wbgc_soft, R.drawable.wbgc_soft, R.drawable.wbgc_soft},
         {R.drawable.wbgc_square, R.drawable.wbgc_square, R.drawable.wbgc_square},
         {R.drawable.wbgc_circle, R.drawable.wbgc_circle, R.drawable.wbgc_circle},
         {R.drawable.wbgc_pill, R.drawable.wbgc_pill, R.drawable.wbgc_pill}}};

    /** Colours for the chosen theme / text colour. */
    static final class Pal { int text, muted, accent, divider, chip, chipOn, prev, next; }

    static Pal pal(Context c) {
        int th = WidgetData.theme(c), tx = WidgetData.textMode(c);
        boolean dark = tx == 2 || (tx == 0 && th == 2); // auto: dark text only on the white theme
        Pal p = new Pal();
        if (dark) { p.text = 0xFF10201A; p.muted = 0xFF4A5A53; p.accent = 0xFF86670F; p.divider = 0x33000000; p.chip = R.drawable.wchip_d; p.chipOn = R.drawable.wchip_on_d; p.prev = R.drawable.ic_w_prev_d; p.next = R.drawable.ic_w_next_d; }
        else { p.text = 0xFFFFFFFF; p.muted = 0xFFAFCBBC; p.accent = 0xFFF4D27A; p.divider = 0x38FFFFFF; p.chip = R.drawable.wchip; p.chipOn = R.drawable.wchip_on; p.prev = R.drawable.ic_w_prev; p.next = R.drawable.ic_w_next; }
        return p;
    }

    /** Tints the small header icon every widget layout carries (R.id.h_icon) with the theme's accent colour; titles get the muted colour. */
    static void head(RemoteViews rv, Pal pl, int titleId) {
        rv.setInt(R.id.h_icon, "setColorFilter", pl.accent);
        if (titleId != 0) rv.setTextColor(titleId, pl.muted);
    }

    static WidgetBase[] providers() {
        return new WidgetBase[]{new PrayerWidget(), new DateWidget(), new WeatherWidget(), new AdhkarWidget(), new TasbeehWidget(), new QuranWidget(), new TilawaWidget()};
    }

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    /** Applies the user's shape (soft / square / circle). A circle on a wide widget becomes a pill so text is never clipped. */
    static void style(Context c, RemoteViews rv, int rootId, int wDp, int hDp, int padDp) {
        String st = WidgetData.style(c);
        boolean squareish = wDp > 0 && hDp > 0 && (float) wDp / hDp <= 1.45f && (float) hDp / wDp <= 1.6f;
        int row = 0, pad = padDp;
        if ("square".equals(st)) row = 1;
        else if ("circle".equals(st)) { row = squareish ? 2 : 3; pad = squareish ? padDp + 14 : padDp + 6; }
        rv.setInt(rootId, "setBackgroundResource", BG[WidgetData.theme(c)][row][WidgetData.glass(c)]);
        int p = dp(c, pad);
        rv.setViewPadding(rootId, p, p, p, p);
    }

    /** Opens the app; "route" is handled by MainActivity -> window.rafiqRoute (e.g. "pray", "quran:18:5"). One PendingIntent per code. */
    static PendingIntent open(Context c, int rc, String route) {
        Intent li = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (li == null) li = new Intent();
        if (route != null && !route.isEmpty()) li.putExtra("route", route);
        return PendingIntent.getActivity(c, rc, li, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static PendingIntent bcast(Context c, int rc, Class<?> cls, String action) {
        Intent i = new Intent(c, cls).setAction(action);
        return PendingIntent.getBroadcast(c, rc, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static boolean anyWidget(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (WidgetBase p : providers()) if (m.getAppWidgetIds(new ComponentName(c, p.getClass())).length > 0) return true;
        if (WxStore.any(c)) return true;
        return LockCard.enabled(c); // the lock-screen card needs the same hourly / next-prayer tick
    }

    static void updateAll(Context c) {
        for (WidgetBase p : providers()) {
            try { p.pushAll(c); } catch (Exception e) { Diag.log(c, "WIDGET_ERR", p.getClass().getSimpleName() + ": " + e); }
        }
        try { WxWidget.pushAll(c); } catch (Exception e) { Diag.log(c, "WIDGET_ERR", "WxWidget: " + e); }
        PrayerWidget.publishPreview(c);
        LockCard.refresh(c); // posts, updates or removes the lock-screen card (never throws)
    }

    /** One alarm: the next full hour (hourly dhikr, midnight date change) or the next prayer, whichever is first. */
    static void scheduleTick(Context c) {
        WxWidget.scheduleTick(c);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = bcast(c, 7001, WidgetTickReceiver.class, ACTION_TICK);
        if (!anyWidget(c)) { am.cancel(pi); return; }
        long off = TrueTime.offset(c), now = System.currentTimeMillis() + off;
        Calendar k = Calendar.getInstance();
        k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 3); k.set(Calendar.MILLISECOND, 0);
        k.add(Calendar.HOUR_OF_DAY, 1);
        long t = k.getTimeInMillis();
        JSONObject nx = WidgetData.nextPrayer(c, now);
        if (nx != null) t = Math.min(t, nx.optLong("at") - off + 1500L); // alarm time is on the phone clock
        try { am.setAndAllowWhileIdle(AlarmManager.RTC, Math.max(t, now + 2000L), pi); } catch (Exception e) { Diag.log(c, "WIDGET_TICK_ERR", String.valueOf(e)); }
    }

    static void afterSync(Context c) {
        updateAll(c);
        scheduleTick(c);
        if (WeatherWorker.needed(c)) WeatherWorker.schedulePeriodic(c); else WeatherWorker.cancelPeriodic(c);
        WeatherWorker.refreshIfStale(c);
    }

    /** Asks the launcher to pin a widget (Android 8+); returns {pin: ok|unsupported|error}. */
    static JSONObject pin(Context c, String type) {
        JSONObject o = new JSONObject();
        try {
            Class<?> cls;
            switch (type == null ? "" : type) {
                case "prayer": cls = PrayerWidget.class; break;
                case "date": cls = DateWidget.class; break;
                case "weather": cls = WeatherWidget.class; break;
                case "adhkar": cls = AdhkarWidget.class; break;
                case "tasbeeh": cls = TasbeehWidget.class; break;
                case "quran": cls = QuranWidget.class; break;
                case "tilawa": cls = TilawaWidget.class; break;
                default: return o.put("pin", "error");
            }
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            if (!m.isRequestPinAppWidgetSupported()) return o.put("pin", "unsupported");
            return o.put("pin", m.requestPinAppWidget(new ComponentName(c, cls), null, null) ? "ok" : "unsupported");
        } catch (Exception e) {
            try { o.put("pin", "error"); } catch (Exception ignored) { }
            return o;
        }
    }
}
