package app.rafiq.muslim;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Calendar;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Twice-a-day weather notification ("رفيق المسلم · طقس"): one in the morning (the day's weather) and one in the evening (the night's).
 * An alarm wakes {@link Receiver}, which hands the job to {@link Job}; the job needs a working internet connection (WorkManager waits for
 * one) and keeps the notification stored (see "pending" below) if there is no internet, and posts it as soon as the internet is back. Settings come from the app's snapshot, key "wn": {on, m:[h,min], e:[h,min]}.
 */
public final class WxNotify {
    private WxNotify() { }

    static final String CH = "weather_daily";
    static final int REQ = 7301, NOTE_M = 7311, NOTE_N = 7312; // (7302 belongs to TilawaService, so the weather notes have their own ids)
    /** A held notification is still posted when the internet comes back up to a day later (the next one of its kind replaces it). */
    static final long MAX_LATE_MS = 24L * 3600_000L;

    static boolean on(Context c) { return WidgetData.snap(c).optJSONObject("wn") == null || WidgetData.snap(c).optJSONObject("wn").optBoolean("on", true); }

    private static int[] hm(JSONObject wn, String k, int h, int m) {
        JSONArray a = wn == null ? null : wn.optJSONArray(k);
        if (a != null && a.length() == 2) return new int[]{Math.max(0, Math.min(23, a.optInt(0, h))), Math.max(0, Math.min(59, a.optInt(1, m)))};
        return new int[]{h, m};
    }

    private static long at(int[] t, int addDays) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, t[0]); c.set(Calendar.MINUTE, t[1]); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_YEAR, addDays);
        return c.getTimeInMillis();
    }

    private static PendingIntent pi(Context c, String kind, long when, boolean create) {
        Intent in = new Intent(c, Receiver.class).setAction("app.rafiq.muslim.WX_NOTIFY").putExtra("kind", kind).putExtra("at", when);
        return PendingIntent.getBroadcast(c, REQ, in, PendingIntent.FLAG_IMMUTABLE | (create ? PendingIntent.FLAG_UPDATE_CURRENT : PendingIntent.FLAG_NO_CREATE));
    }

    private static final String K_ARMED = "wxn_armed_at";

    /** Arms the next of the two daily alarms (or removes it when the option is off). Safe to call as often as needed. */
    public static void arm(Context c) { arm(c, false); }

    /**
     * fromAlarm = true when called by the alarm's own receiver: an alarm that fires a little early must not re-arm itself for the same slot.
     * Any other caller must never replace an alarm that is about to fire (that would push today's notification to tomorrow).
     */
    static void arm(Context c, boolean fromAlarm) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            if (!on(c)) { PendingIntent old = pi(c, "m", 0, false); if (old != null) { am.cancel(old); old.cancel(); } return; }
            long now = System.currentTimeMillis(), armed = WidgetData.prefs(c).getLong(K_ARMED, 0);
            if (!fromAlarm && armed > 0 && Math.abs(armed - now) < 8000L) return; // due right now: the receiver re-arms by itself
            JSONObject wn = WidgetData.snap(c).optJSONObject("wn");
            int[] m = hm(wn, "m", 7, 30), e = hm(wn, "e", 20, 0);
            long margin = fromAlarm ? 60_000L : 0L;
            long tm = at(m, 0), te = at(e, 0);
            if (tm <= now + margin) tm = at(m, 1);
            if (te <= now + margin) te = at(e, 1);
            boolean morning = tm <= te;
            long when = morning ? tm : te;
            PendingIntent p = pi(c, morning ? "m" : "n", when, true);
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, p);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, p);
            WidgetData.prefs(c).edit().putLong(K_ARMED, when).apply();
        } catch (Throwable t) { Diag.log(c, "WX_NOTIFY_ARM", String.valueOf(t)); }
    }

    /** Safety net (called by AlarmGuardWorker every ~15 min): arms again when the system or a battery "cleaner" dropped the alarm while the app was closed. */
    public static void ensureArmed(Context c) {
        try {
            if (!on(c)) return;
            long now = System.currentTimeMillis(), armed = WidgetData.prefs(c).getLong(K_ARMED, 0);
            if (armed > 0 && Math.abs(armed - now) < 8000L) return;
            boolean pending = pi(c, "m", 0, false) != null;
            if (!pending || armed <= 0 || armed < now - 8000L) { Diag.log(c, "WX_NOTIFY_GUARD", "alarm missing or overdue - re-armed (pending=" + pending + ")"); arm(c, false); }
        } catch (Throwable t) { Diag.log(c, "WX_NOTIFY_GUARD", String.valueOf(t)); }
    }

    public static class Receiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent in) {
            final Context c = ctx.getApplicationContext();
            arm(c, true); // first: whatever happens next, tomorrow's alarm is set
            final String kind = "n".equals(in.getStringExtra("kind")) ? "n" : "m";
            final long at = in.getLongExtra("at", System.currentTimeMillis());
            Diag.log(c, "WX_NOTIFY_FIRED", "kind=" + kind + " late=" + ((System.currentTimeMillis() - at) / 1000) + "s");
            if (!on(c)) return;
            final PendingResult pr = goAsync();
            new Thread(() -> {
                try {
                    // Store it first: from now on the notification is "owed" until it is really posted, whatever happens to the network or the process.
                    setPending(c, kind, at);
                    // The alarm has just woken the phone and the system lets us use the network for a few seconds: try right now (only if online).
                    if (!(online(c) && flushPending(c, 4500))) schedulePendingWork(c); // offline / failed: stays stored, posted as soon as the internet is back
                } catch (Throwable t) { Diag.log(c, "WX_NOTIFY_RX", String.valueOf(t)); }
                finally { pr.finish(); }
            }, "wx-notify").start();
        }
    }

    // ---------- pending (stored until the internet is back) ----------
    private static final AtomicBoolean FLUSHING = new AtomicBoolean(false);
    private static String pkey(String kind) { return "wxn_pend_" + ("n".equals(kind) ? "n" : "m"); }
    static long pending(Context c, String kind) { return WidgetData.prefs(c).getLong(pkey(kind), 0); }
    static void setPending(Context c, String kind, long at) { WidgetData.prefs(c).edit().putLong(pkey(kind), at).commit(); }
    /** Clears the held notification, unless a newer one of the same kind has replaced it in the meantime. */
    static void clearPending(Context c, String kind, long at) { if (pending(c, kind) == at) WidgetData.prefs(c).edit().remove(pkey(kind)).commit(); }
    static boolean hasPending(Context c) { return pending(c, "m") > 0 || pending(c, "n") > 0; }

    static boolean online(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n = cm == null ? null : cm.getActiveNetwork();
            NetworkCapabilities nc = n == null ? null : cm.getNetworkCapabilities(n);
            return nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        } catch (Throwable t) { return false; }
    }

    /** Posts every held notification. true = nothing is left. false = something is left, or another thread is busy posting (callers then keep a job waiting). */
    static boolean flushPending(Context c, int timeoutMs) {
        if (!FLUSHING.compareAndSet(false, true)) return false;
        try {
            boolean left = false;
            for (String k : new String[]{"m", "n"}) {
                long at = pending(c, k);
                if (at <= 0) continue;
                if (Job.deliver(c, k, at, timeoutMs) == Job.DONE) clearPending(c, k, at); else left = true;
            }
            return !left;
        } catch (Throwable t) { Diag.log(c, "WX_NOTIFY_FLUSH", String.valueOf(t)); return false; }
        finally { FLUSHING.set(false); }
    }

    /** A job that runs the moment the phone has a working connection (kept by the system across restarts). */
    static void schedulePendingWork(Context c) {
        try {
            WorkManager.getInstance(c).enqueueUniqueWork("rafiq_wx_notify_pending", ExistingWorkPolicy.REPLACE,
                    new OneTimeWorkRequest.Builder(Job.class).setConstraints(WeatherWorker.net()).build());
        } catch (Throwable t) { Diag.log(c, "WX_NOTIFY_WORK", String.valueOf(t)); }
    }

    /** Called when the app opens, after a reboot and by the 15-minute guard: posts what is held if online, otherwise makes sure a job is waiting for the internet. */
    public static void flushIfPending(Context c) {
        try {
            if (!hasPending(c)) return;
            if (!online(c) || !flushPending(c, 8000)) schedulePendingWork(c);
        } catch (Throwable t) { Diag.log(c, "WX_NOTIFY_FLUSH", String.valueOf(t)); }
    }

    private static ConnectivityManager.NetworkCallback netCb;

    /** While the app is open: the moment the internet comes back, post what is held (no waiting for the system's job). */
    public static synchronized void watch(Context ctx, boolean start) {
        final Context c = ctx.getApplicationContext();
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return;
            if (!start) { if (netCb != null) { cm.unregisterNetworkCallback(netCb); netCb = null; } return; }
            if (netCb != null) return;
            netCb = new ConnectivityManager.NetworkCallback() {
                @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities nc) {
                    if (!nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) || !hasPending(c)) return;
                    new Thread(() -> { if (!flushPending(c, 8000)) schedulePendingWork(c); }, "wx-notify-net").start();
                }
            };
            cm.registerDefaultNetworkCallback(netCb);
        } catch (Throwable t) { netCb = null; Diag.log(c, "WX_NOTIFY_WATCH", String.valueOf(t)); }
    }

    // ---------- text ----------
    private static final int[] CODES = {0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 99};
    private static final String[] EN = {"Clear", "Mostly clear", "Partly cloudy", "Cloudy", "Fog", "Dense fog", "Light drizzle", "Drizzle", "Heavy drizzle",
            "Freezing drizzle", "Heavy freezing drizzle", "Light rain", "Rain", "Heavy rain", "Freezing rain", "Heavy freezing rain", "Light snow", "Snow", "Heavy snow",
            "Snow grains", "Rain showers", "Heavy rain showers", "Violent rain showers", "Snow showers", "Heavy snow showers", "Thunderstorm", "Thunderstorm with hail", "Severe thunderstorm with hail"};

    static String label(Context c, int code, boolean en) {
        if (en) { for (int i = 0; i < CODES.length; i++) if (CODES[i] == code) return EN[i]; return "—"; }
        JSONObject wx = WidgetData.snap(c).optJSONObject("wx");
        JSONObject lb = wx == null ? null : wx.optJSONObject("labels");
        String s = lb == null ? "" : lb.optString(String.valueOf(code), "");
        return s.isEmpty() ? "—" : s;
    }

    static String num(int n, boolean en) {
        String s = String.valueOf(n);
        if (en) return s;
        StringBuilder b = new StringBuilder();
        for (char ch : s.toCharArray()) b.append(ch >= '0' && ch <= '9' ? (char) ('٠' + (ch - '0')) : ch == '-' ? '-' : ch);
        return b.toString();
    }

    // ---------- the job ----------
    public static class Job extends Worker {
        public Job(@NonNull Context c, @NonNull WorkerParameters p) { super(c, p); }

        static final int DONE = 0, RETRY = 1;

        @NonNull @Override public Result doWork() {
            Context c = getApplicationContext();
            // the internet is up (that is this job's constraint): post everything that is held. Whatever is still left is kept for the next trigger (app open, guard, network change).
            return !flushPending(c, 12000) && getRunAttemptCount() < 5 ? Result.retry() : Result.success();
        }

        /** Fetches the forecast and posts the notification. DONE = nothing more to do (posted, switched off, or too late); RETRY = try again later. */
        static int deliver(Context c, String kindStr, long at, int timeoutMs) {
            if (!on(c)) return DONE;
            if (System.currentTimeMillis() - at > MAX_LATE_MS) return DONE; // too late to be useful
            boolean morning = !"n".equals(kindStr);
            JSONObject snap = WidgetData.snap(c), loc = snap.optJSONObject("loc");
            if (loc == null || Double.isNaN(loc.optDouble("lat")) || Double.isNaN(loc.optDouble("lng"))) { Diag.log(c, "WX_NOTIFY", "no saved location - open the app once and pick a city"); return DONE; }
            boolean en = "en".equals(snap.optString("lang", "ar"));
            HttpURLConnection h = null;
            try {
                String u = String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,apparent_temperature,weather_code"
                        + "&hourly=temperature_2m,weather_code,precipitation_probability&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max"
                        + "&timezone=auto&forecast_days=2", loc.optDouble("lat"), loc.optDouble("lng"));
                h = (HttpURLConnection) new URL(u).openConnection();
                h.setConnectTimeout(timeoutMs); h.setReadTimeout(timeoutMs);
                if (h.getResponseCode() != 200) return RETRY;
                StringBuilder sb = new StringBuilder();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"))) { String ln; while ((ln = r.readLine()) != null) sb.append(ln); }
                JSONObject j = new JSONObject(sb.toString());
                post(c, j, morning, en, loc.optString("name", ""));
                return DONE;
            } catch (Exception e) {
                Diag.log(c, "WX_NOTIFY", String.valueOf(e));
                return RETRY;
            } finally { if (h != null) h.disconnect(); }
        }

        private static void post(Context c, JSONObject j, boolean morning, boolean en, String city) throws Exception {
            JSONObject d = j.getJSONObject("daily"), cur = j.getJSONObject("current");
            int now = (int) Math.round(cur.getDouble("temperature_2m"));
            int code, hi = 0, lo, rain;
            if (morning) {
                code = d.getJSONArray("weather_code").getInt(0);
                hi = (int) Math.round(d.getJSONArray("temperature_2m_max").getDouble(0));
                lo = (int) Math.round(d.getJSONArray("temperature_2m_min").getDouble(0));
                rain = d.getJSONArray("precipitation_probability_max").optInt(0, 0);
            } else {
                JSONObject hr = j.getJSONObject("hourly");
                JSONArray ts = hr.getJSONArray("time"), tp = hr.getJSONArray("temperature_2m"), wc = hr.getJSONArray("weather_code"), pp = hr.getJSONArray("precipitation_probability");
                String today = d.getJSONArray("time").getString(0), tomorrow = d.getJSONArray("time").getString(1);
                double low = 99; rain = 0; code = wc.optInt(0); int codeAt = -1;
                for (int i = 0; i < ts.length(); i++) {
                    String t = ts.getString(i), day = t.substring(0, 10); int hh = Integer.parseInt(t.substring(11, 13));
                    boolean night = (day.equals(today) && hh >= 19) || (day.equals(tomorrow) && hh <= 5);
                    if (!night) continue;
                    low = Math.min(low, tp.optDouble(i, 99)); rain = Math.max(rain, pp.optInt(i, 0));
                    if (codeAt < 0 && hh >= 22) { codeAt = i; code = wc.optInt(i, code); }
                }
                if (low == 99) low = d.getJSONArray("temperature_2m_min").getDouble(1);
                lo = (int) Math.round(low);
                if (codeAt < 0) code = cur.optInt("weather_code", code);
            }
            // Google-style layout: title = "now° · condition", one summary line, the expanded text adds the place; the city sits right after the word Weather in the title; the header (sub text) is left empty
            int feel = (int) Math.round(cur.optDouble("apparent_temperature", now));
            String title = (en ? "Weather" : "طقس") + (city.isEmpty() ? "" : " " + city) + " · " + num(now, en) + "° · " + label(c, code, en);
            String rainTxt = rain >= 30 ? (en ? "Chance of rain " + rain + "%" : "احتمال المطر " + num(rain, false) + "٪") : "";
            String range, head;
            if (morning) {
                range = en ? "High " + hi + "° · Low " + lo + "°" : "العظمى " + num(hi, false) + "° · الصغرى " + num(lo, false) + "°";
                head = en ? "Today's weather" : "طقس النهار";
            } else {
                range = en ? "Tonight's low " + lo + "°" : "الصغرى الليلة " + num(lo, false) + "°";
                head = en ? "Tonight's weather" : "طقس الليل";
            }
            String feelTxt = en ? "Feels like " + feel + "°" : "الحرارة المحسوسة: " + num(feel, false) + "°";
            String text = feelTxt + " · " + range;
            String big = feelTxt + "\n" + range + (rainTxt.isEmpty() ? "" : "\n" + rainTxt) + "\n" + head + (city.isEmpty() ? "" : (en ? " in " : " في ") + city);
            WxNotify.notify(c, title, text, big, "", WxIcon.make(code, !morning, now, en), WxIcon.small(code, !morning), WxIcon.tint(c, code, !morning), morning ? 1 : 2, en);
        }
    }

    static void channel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || nm.getNotificationChannel(CH) != null) return;
        NotificationChannel ch = new NotificationChannel(CH, "الطقس", NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("حالة طقس النهار في الصباح وطقس الليل في المساء");
        ch.setSound(AdhanService.chimeUri(c), AdhanService.chimeAttrs());
        nm.createNotificationChannel(ch);
    }

    static void notify(Context c, String title, String text, String big, String sub, android.graphics.Bitmap icon, int smallRes, int tint, int slot, boolean en) {
        try {
            channel(c);
            if (!NotificationManagerCompat.from(c).areNotificationsEnabled()) Diag.log(c, "WX_NOTIFY_POST", "notifications are blocked for the app in the phone settings");
            Intent open = new Intent(c, MainActivity.class).putExtra("route", "weather").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent tap = PendingIntent.getActivity(c, 7300 + slot, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            androidx.core.app.NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH)
                    .setSmallIcon(smallRes).setColor(tint)
                    .setContentTitle(title).setContentText(text).setStyle(new NotificationCompat.BigTextStyle().bigText(big))
                    .setLargeIcon(icon).setSubText(sub == null || sub.isEmpty() ? null : sub)
                    .setAutoCancel(true).setContentIntent(tap).setCategory(NotificationCompat.CATEGORY_STATUS).setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setSound(AdhanService.chimeUri(c))
                    .addAction(0, en ? "Full forecast" : "عرض توقعات الطقس الكاملة", tap);
            NotificationManagerCompat.from(c).notify(slot == 2 ? NOTE_N : NOTE_M, b.build());
            Diag.log(c, "WX_NOTIFY_POSTED", title);
        } catch (SecurityException ignored) { // notification permission not granted
        } catch (Throwable t) { Diag.log(c, "WX_NOTIFY_POST", String.valueOf(t)); }
    }
}
