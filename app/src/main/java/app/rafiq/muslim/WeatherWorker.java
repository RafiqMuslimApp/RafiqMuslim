package app.rafiq.muslim;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** Fetches the current weather for the app's saved location (Open-Meteo, same as the app) and refreshes the weather widget. */
public class WeatherWorker extends Worker {
    static final String UNIQUE = "rafiq_weather_widget", ONCE = "rafiq_weather_widget_once";

    public WeatherWorker(@NonNull Context c, @NonNull WorkerParameters p) { super(c, p); }

    static Constraints net() { return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(); }

    static boolean weatherWidgetExists(Context c) {
        return android.appwidget.AppWidgetManager.getInstance(c).getAppWidgetIds(new android.content.ComponentName(c, WeatherWidget.class)).length > 0;
    }

    /** Weather is needed by the weather widget and by the lock-screen card (when it shows the weather). */
    static boolean prayerWidgetExists(Context c) {
        return android.appwidget.AppWidgetManager.getInstance(c).getAppWidgetIds(new android.content.ComponentName(c, PrayerWidget.class)).length > 0;
    }

    static boolean wxStyleExists(Context c) {
        for (int id : WxStore.liveIds(c)) { { String ws = WxStore.toCfg(WxStore.cfg(c, id)).style; if ("wx_now".equals(ws) || "wx_classic".equals(ws)) return true; } }
        return false;
    }

    static boolean needed(Context c) { return weatherWidgetExists(c) || prayerWidgetExists(c) || LockCard.wantsWeather(c) || wxStyleExists(c); }

    static void schedulePeriodic(Context c) {
        WorkManager.getInstance(c).enqueueUniquePeriodicWork(UNIQUE, ExistingPeriodicWorkPolicy.KEEP,
                new PeriodicWorkRequest.Builder(WeatherWorker.class, 30, TimeUnit.MINUTES).setConstraints(net()).build());
    }

    static void cancelPeriodic(Context c) {
        if (!needed(c)) WorkManager.getInstance(c).cancelUniqueWork(UNIQUE);
    }

    static void fetchNow(Context c) {
        WorkManager.getInstance(c).enqueueUniqueWork(ONCE, androidx.work.ExistingWorkPolicy.REPLACE,
                new OneTimeWorkRequest.Builder(WeatherWorker.class).setConstraints(net()).build());
    }

    /** Called after every app sync / tick: fetch when the cache is older than 30 min or the location changed. */
    static void refreshIfStale(Context c) {
        if (!needed(c)) return;
        SharedPreferences p = WidgetData.prefs(c);
        JSONObject loc = WidgetData.snap(c).optJSONObject("loc");
        String key = loc == null ? "" : loc.optDouble("lat") + "," + loc.optDouble("lng");
        if (System.currentTimeMillis() - p.getLong("wx_ts", 0) > 30 * 60_000L || !key.equals(p.getString("wx_key", ""))) fetchNow(c);
    }

    @NonNull @Override public Result doWork() {
        Context c = getApplicationContext();
        JSONObject loc = WidgetData.snap(c).optJSONObject("loc");
        if (loc == null || Double.isNaN(loc.optDouble("lat")) || Double.isNaN(loc.optDouble("lng"))) return Result.success();
        HttpURLConnection h = null;
        try {
            String u = String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code,is_day&timezone=auto",
                    loc.optDouble("lat"), loc.optDouble("lng"));
            h = (HttpURLConnection) new URL(u).openConnection();
            h.setConnectTimeout(12000); h.setReadTimeout(12000);
            if (h.getResponseCode() != 200) return Result.retry();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"))) { String ln; while ((ln = r.readLine()) != null) sb.append(ln); }
            JSONObject cur = new JSONObject(sb.toString()).getJSONObject("current");
            WidgetData.prefs(c).edit().putFloat("wx_t", (float) cur.getDouble("temperature_2m")).putInt("wx_c", cur.getInt("weather_code"))
                    .putLong("wx_ts", System.currentTimeMillis()).putString("wx_key", loc.optDouble("lat") + "," + loc.optDouble("lng")).apply();
            new WeatherWidget().pushAll(c);
            new PrayerWidget().pushAll(c);
            LockCard.refresh(c);
            return Result.success();
        } catch (Exception e) {
            Diag.log(c, "WX_WIDGET", String.valueOf(e));
            return Result.retry();
        } finally { if (h != null) h.disconnect(); }
    }
}
