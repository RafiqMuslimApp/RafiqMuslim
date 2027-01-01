package app.rafiq.muslim;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.SizeF;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Current temperature + condition. Fetched natively (same Open-Meteo endpoint and Arabic labels as the app) so it refreshes with the app closed. */
public class WeatherWidget extends WidgetBase {
    @Override SizeF[] sizes() { return new SizeF[]{new SizeF(110, 110), new SizeF(200, 110)}; }

    /** WMO weather code -> emoji. */
    static String icon(int k) {
        if (k == 0) return "\u2600\uFE0F";
        if (k == 1) return "\uD83C\uDF24\uFE0F";
        if (k == 2) return "\u26C5";
        if (k == 3) return "\u2601\uFE0F";
        if (k == 45 || k == 48) return "\uD83C\uDF2B\uFE0F";
        if (k >= 51 && k <= 57) return "\uD83C\uDF26\uFE0F";
        if ((k >= 61 && k <= 67) || (k >= 80 && k <= 82)) return "\uD83C\uDF27\uFE0F";
        if ((k >= 71 && k <= 77) || k == 85 || k == 86) return "\u2744\uFE0F";
        if (k >= 95) return "\u26C8\uFE0F";
        return "\uD83C\uDF21\uFE0F";
    }

    /** WMO weather code -> bundled vector icon (drawn in the app, so it looks identical on every phone and Android version, offline). */
    static int iconRes(int k) {
        if (k == 0) return R.drawable.wx_clear;
        if (k == 1 || k == 2) return R.drawable.wx_partly;
        if (k == 3) return R.drawable.wx_cloud;
        if (k == 45 || k == 48) return R.drawable.wx_fog;
        if ((k >= 51 && k <= 67) || (k >= 80 && k <= 82)) return R.drawable.wx_rain;
        if ((k >= 71 && k <= 77) || k == 85 || k == 86) return R.drawable.wx_snow;
        if (k >= 95) return R.drawable.wx_storm;
        return R.drawable.wx_unknown;
    }

    @Override RemoteViews build(Context c, int w, int h) {
        boolean wide = w >= 200;
        RemoteViews rv = new RemoteViews(c.getPackageName(), wide ? R.layout.widget_weather_m : R.layout.widget_weather_s);
        WidgetUpdater.style(c, rv, R.id.wroot, w, h, 10);
        WidgetUpdater.Pal pl = WidgetUpdater.pal(c);
        rv.setTextColor(R.id.w_temp, pl.text);
        rv.setTextColor(R.id.w_label, pl.text);
        rv.setTextColor(R.id.w_city, pl.accent);
        rv.setTextColor(R.id.w_upd, pl.muted);
        WidgetUpdater.head(rv, pl, 0);
        SharedPreferences p = WidgetData.prefs(c);
        long ts = p.getLong("wx_ts", 0);
        boolean has = ts > 0; // offline: keep showing the last known weather (with its update time) instead of blanking it
        rv.setTextViewText(R.id.w_city, WidgetData.locName(c).isEmpty() ? "الطقس" : WidgetData.locName(c));
        if (has) {
            rv.setTextViewText(R.id.w_temp, Math.round(p.getFloat("wx_t", 0)) + "°");
            rv.setImageViewResource(R.id.w_icon, iconRes(p.getInt("wx_c", 0)));
            String lab = WidgetData.weatherLabel(c, p.getInt("wx_c", 0));
            rv.setTextViewText(R.id.w_label, lab.isEmpty() ? " " : lab);
            boolean old = System.currentTimeMillis() - ts > 20 * 3600_000L;
            rv.setTextViewText(R.id.w_upd, "آخر تحديث " + new SimpleDateFormat(old ? "d MMM h:mm a" : "h:mm a", Locale.forLanguageTag("ar")).format(new Date(ts)));
        } else {
            rv.setTextViewText(R.id.w_temp, "--°");
            rv.setImageViewResource(R.id.w_icon, iconRes(-1));
            rv.setTextViewText(R.id.w_label, WidgetData.hasSnapshot(c) ? "جارٍ التحديث…" : "افتح التطبيق لتحديد موقعك");
            rv.setTextViewText(R.id.w_upd, " ");
        }
        rv.setOnClickPendingIntent(R.id.wroot, WidgetUpdater.open(c, 103, "weather"));
        return rv;
    }

    @Override public void onEnabled(Context c) { super.onEnabled(c); WeatherWorker.schedulePeriodic(c); WeatherWorker.fetchNow(c); }
    @Override public void onDisabled(Context c) { super.onDisabled(c); WeatherWorker.cancelPeriodic(c); }
}
