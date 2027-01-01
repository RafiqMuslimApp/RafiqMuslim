package app.rafiq.muslim;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Keeps the adhan schedule + generic reminders (hourly dhikr...) in SharedPreferences and arms exactly ONE
 * AlarmManager alarm: the earliest upcoming item. Every item has a stable id/key => no duplicate alarms.
 * Phase-2 changes: one malformed item can no longer prevent arming, every arm/skip is written to {@link Diag},
 * and the "already played" key is only recorded after the service was really started (see AdhanReceiver).
 */
public class AdhanScheduler {
    static final String PREFS = "adhan_prefs";
    static final String K_LIST = "list", K_NOTES = "notes", K_TEST = "test", K_TIMES = "times", K_ARMED = "armed", K_ARMED_AT = "armedAt", K_PLAYED = "played";
    static final String K_ARMED_TRIG = "armedTrig", K_ARMED_PRE = "armedPre";
    /** التحميل المسبق قبل الوقت (ثوانٍ): يجهّز المشغّل، والصوت يبدأ في ثانية الصلاة */
    static final long PRELOAD_LEAD_MS = 12000L;
    static final String ACTION = "app.rafiq.muslim.ADHAN_ALARM";
    private static final Pattern PRAYER_KEY = Pattern.compile("^\\d{4}-\\d{1,2}-\\d{1,2}-([0-5])$");

    static final String K_SAL = "sal_on";

    static final String K_SALT = "sal_times";

    /** Custom daily times (minutes after midnight, sorted) chosen by the user, or null = the automatic schedule. */
    static int[] salawatTimes(Context c) {
        String s = prefs(c).getString(K_SALT, null);
        if (s == null) return null;
        try {
            JSONArray a = new JSONArray(s);
            int[] r = new int[a.length()];
            for (int i = 0; i < r.length; i++) r[i] = a.getInt(i);
            java.util.Arrays.sort(r);
            return r;
        } catch (Exception e) { return null; }
    }

    public static void setSalawatTimes(Context c, JSONArray t) {
        SharedPreferences.Editor ed = prefs(c).edit();
        if (t == null) ed.remove(K_SALT); else ed.putString(K_SALT, t.toString());
        ed.apply();
        Diag.log(c, "SALAWAT", t == null ? "schedule: automatic" : "schedule: custom " + t);
    }

    public static boolean salawatOn(Context c) { return prefs(c).getBoolean(K_SAL, true); }

    public static void setSalawat(Context c, boolean on) {
        prefs(c).edit().putBoolean(K_SAL, on).apply();
        Diag.log(c, "SALAWAT", on ? "enabled" : "disabled");
    }

    /** True when an adhan (also a muted one) falls within 10 minutes of {@code t}: the salawat reminder never overlaps it. */
    private static boolean nearAdhan(Context c, long t) {
        for (String k : new String[] { K_LIST, K_TIMES }) {
            JSONArray a = read(c, k);
            for (int i = 0; i < a.length(); i++) {
                try { if (Math.abs(a.getJSONObject(i).getLong("at") - (t + TrueTime.offset(c))) < 10L * 60 * 1000) return true; } catch (Exception ignored) { }
            }
        }
        return false;
    }

    /**
     * Next "salawat on the Prophet" reminder: every 4 hours (08, 12, 16, 20) and every 2 hours on Friday (08..22),
     * never at night, never within 10 minutes of an adhan. Local device time. Returns null when switched off.
     */
    static JSONObject nextSalawat(Context c, long now) {
        if (!salawatOn(c)) return null;
        try {
            java.util.Calendar base = java.util.Calendar.getInstance();
            base.setTimeInMillis(now);
            int[] custom = salawatTimes(c);
            if (custom != null) {
                for (int d = 0; d < 3 && custom.length > 0; d++) {
                    for (int idx = 0; idx < custom.length; idx++) {
                        java.util.Calendar day = (java.util.Calendar) base.clone();
                        day.add(java.util.Calendar.DAY_OF_YEAR, d);
                        day.set(java.util.Calendar.HOUR_OF_DAY, custom[idx] / 60);
                        day.set(java.util.Calendar.MINUTE, custom[idx] % 60);
                        day.set(java.util.Calendar.SECOND, 0);
                        day.set(java.util.Calendar.MILLISECOND, 0);
                        long at = day.getTimeInMillis();
                        if (at <= now + 500 || nearAdhan(c, at)) continue;
                        int y = day.get(java.util.Calendar.YEAR), mo = day.get(java.util.Calendar.MONTH) + 1, dd = day.get(java.util.Calendar.DAY_OF_MONTH);
                        return new JSONObject()
                            .put("id", ((y % 100) * 10000 + mo * 100 + dd) * 100 + 30 + (idx % 60))
                            .put("key", "sal-" + y + "-" + mo + "-" + dd + "-c" + custom[idx])
                            .put("at", at).put("title", "الصلاة على النبي ﷺ").put("body", "اللهم صلِّ على محمد وعلى آل محمد")
                            .put("sound", "salawat").put("ch", "salawat").put("play", true).put("notif", true);
                    }
                }
                return null;
            }
            for (int d = 0; d < 9; d++) {
                java.util.Calendar day = (java.util.Calendar) base.clone();
                day.add(java.util.Calendar.DAY_OF_YEAR, d);
                int step = day.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.FRIDAY ? 2 : 4;
                for (int h = 8; h <= 22; h += step) {
                    day.set(java.util.Calendar.HOUR_OF_DAY, h);
                    day.set(java.util.Calendar.MINUTE, 0);
                    day.set(java.util.Calendar.SECOND, 0);
                    day.set(java.util.Calendar.MILLISECOND, 0);
                    long at = day.getTimeInMillis();
                    if (at <= now + 500 || nearAdhan(c, at)) continue;
                    int y = day.get(java.util.Calendar.YEAR), mo = day.get(java.util.Calendar.MONTH) + 1, dd = day.get(java.util.Calendar.DAY_OF_MONTH);
                    return new JSONObject()
                        .put("id", ((y % 100) * 10000 + mo * 100 + dd) * 100 + h)
                        .put("key", "sal-" + y + "-" + mo + "-" + dd + "-" + h)
                        .put("at", at).put("title", "الصلاة على النبي ﷺ").put("body", "اللهم صلِّ على محمد وعلى آل محمد")
                        .put("sound", "salawat").put("ch", "salawat").put("play", true).put("notif", true);
                }
            }
        } catch (Exception e) { Diag.log(c, "SALAWAT_ERR", e.toString()); }
        return null;
    }

    /** Ids 9401..9550 are the spoken \"adhan in 5 minutes\" notices (see reschedPreFajr in the page): part of the prayer, so armed like it. */
    static boolean isPreAdhanId(int id) { return id >= 9401 && id <= 9550; }

    /**
     * Safety net run by {@link AlarmGuardWorker} and after boot: makes sure an alarm is really armed even if the system or a battery
     * \"cleaner\" dropped it while the app was closed. Never touches an alarm that is about to fire (scheduleNext would skip it).
     */
    public static void ensureArmed(Context c) {
        try {
            long now = System.currentTimeMillis(), trig = prefs(c).getLong(K_ARMED_TRIG, 0);
            if (trig > 0 && Math.abs(trig - now) < 8000) return; // due right now: the receiver re-arms by itself
            boolean pending = armedInfo(c).optBoolean("pendingExists", false);
            if (!pending || (trig > 0 && trig < now - 8000)) Diag.log(c, "GUARD", "alarm was missing or overdue - re-armed (pending=" + pending + ")");
            scheduleNext(c); // idempotent: cancels the armed alarm and arms the earliest upcoming item again
        } catch (Exception e) { Diag.log(c, "GUARD_ERR", e.toString()); }
    }

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static JSONArray read(Context c, String k) {
        try { return new JSONArray(prefs(c).getString(k, "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    public static void saveAdhan(Context c, JSONArray items) {
        prefs(c).edit().putString(K_LIST, items.toString()).apply();
    }

    /** All five daily prayer times (also muted ones) as {pi, at, l=label}: only used to show "next prayer" on the adhan screen. */
    public static void saveTimes(Context c, JSONArray times) {
        if (times != null) prefs(c).edit().putString(K_TIMES, times.toString()).apply();
    }

    /** The first prayer after {@code after} (epoch ms) or null when unknown. The label was formatted by the app itself (same as its own screens). */
    static JSONObject nextPrayer(Context c, long after) {
        JSONArray a = read(c, K_TIMES);
        JSONObject best = null;
        for (int i = 0; i < a.length(); i++) {
            try {
                JSONObject o = a.getJSONObject(i);
                if (o.getLong("at") > after && (best == null || o.getLong("at") < best.getLong("at"))) best = o;
            } catch (Exception ignored) { }
        }
        return best;
    }

    /** The app-formatted time label of prayer {@code pi} whose time is closest to {@code at} (within 24 h), or "" when unknown - never a guess. */
    static String labelFor(Context c, int pi, long at) {
        JSONArray a = read(c, K_TIMES);
        JSONObject best = null;
        long bestDiff = Long.MAX_VALUE;
        for (int i = 0; i < a.length(); i++) {
            try {
                JSONObject o = a.getJSONObject(i);
                if (o.getInt("pi") != pi) continue;
                long d = Math.abs(o.getLong("at") - at);
                if (d < bestDiff) { bestDiff = d; best = o; }
            } catch (Exception ignored) { }
        }
        return best != null && bestDiff <= 24L * 3600 * 1000 ? best.optString("l") : "";
    }

    /** One-shot test alarm that travels the exact same path as a real prayer (alarm -> receiver -> service -> sound -> screen). */
    public static void testSchedule(Context c, JSONObject item) {
        prefs(c).edit().putString(K_TEST, new JSONArray().put(item).toString()).apply();
    }

    /** Replace/add reminder items {id,title,body,at}. */
    public static void notesSchedule(Context c, JSONArray items) {
        try {
            long now = System.currentTimeMillis(); // reminders are phone-clock times
            JSONArray old = read(c, K_NOTES), out = new JSONArray();
            for (int i = 0; i < old.length(); i++) {
                JSONObject o = old.getJSONObject(i);
                boolean replaced = false;
                for (int j = 0; j < items.length(); j++) if (items.getJSONObject(j).optInt("id", -1) == o.optInt("id")) replaced = true;
                if (!replaced && o.optLong("at") > now - 3600000L) out.put(o);
            }
            for (int j = 0; j < items.length(); j++) {
                JSONObject n = items.getJSONObject(j);
                if (n.optLong("at") <= now) continue;
                n.put("key", "n" + n.optInt("id") + "@" + n.optLong("at")).put("play", false).put("notif", true).put("ch", "reminders");
                out.put(n);
            }
            prefs(c).edit().putString(K_NOTES, out.toString()).apply();
        } catch (Exception e) { Diag.log(c, "NOTES_ERR", e.toString()); }
    }

    public static void notesCancel(Context c, JSONArray ids) {
        try {
            JSONArray old = read(c, K_NOTES), out = new JSONArray();
            for (int i = 0; i < old.length(); i++) {
                JSONObject o = old.getJSONObject(i);
                boolean drop = false;
                for (int j = 0; j < ids.length(); j++) if (ids.optInt(j, -1) == o.optInt("id")) drop = true;
                if (!drop) out.put(o);
            }
            prefs(c).edit().putString(K_NOTES, out.toString()).apply();
        } catch (Exception e) { Diag.log(c, "NOTES_ERR", e.toString()); }
    }

    static Intent baseIntent(Context c) { return new Intent(c, AdhanReceiver.class).setAction(ACTION); }

    /** The broadcast intent (with every extra the receiver needs) for one schedule item. Also used to handle items that fall on the same minute. */
    static Intent intentFor(Context c, JSONObject best) {
        return baseIntent(c)
            .putExtra("id", best.optInt("id"))
            .putExtra("at", best.optLong("at"))
            .putExtra("key", best.optString("key"))
            .putExtra("pi", prayerIndex(best))
            .putExtra("route", best.optString("route"))
            .putExtra("title", best.optString("title", "الأذان"))
            .putExtra("body", best.optString("body"))
            .putExtra("say", best.optString("say"))
            .putExtra("did", best.optString("did"))
            .putExtra("sound", best.optString("sound"))
            .putExtra("ch", best.optString("ch", "adhan"))
            .putExtra("play", best.optBoolean("play", true))
            .putExtra("notif", best.optBoolean("notif", true))
            .putExtra("tts", best.optBoolean("tts", false))
            .putExtra("pre", best.optBoolean("pre", false))
            .putExtra("clk", best.optBoolean("clk", false)); // true: `at` is a real instant (prayer), false: phone-clock time (reminder)
    }

    /**
     * Other reminders / salawat that are due at the very same moment as the one that just fired (a dhikr and the hadith or the salawat
     * can share a minute). Without this only one of them would ever be delivered, because the scheduler arms strictly-later items only.
     */
    static java.util.List<JSONObject> dueTogether(Context c, long at, String exceptKey) { // `at` = phone-clock moment
        java.util.ArrayList<JSONObject> out = new java.util.ArrayList<>();
        if (at <= 0) return out;
        JSONArray a = read(c, K_NOTES);
        for (int i = 0; i < a.length(); i++) {
            try {
                JSONObject o = a.getJSONObject(i);
                if (Math.abs(o.getLong("at") - at) <= 1500 && !o.optString("key").equals(exceptKey)) out.add(o);
            } catch (Exception ignored) { }
        }
        JSONObject sal = nextSalawat(c, at - 2000);
        if (sal != null && Math.abs(sal.optLong("at") - at) <= 1500 && !sal.optString("key").equals(exceptKey)) out.add(sal);
        return out;
    }

    static int flags(boolean create) {
        return PendingIntent.FLAG_IMMUTABLE | (create ? PendingIntent.FLAG_UPDATE_CURRENT : PendingIntent.FLAG_NO_CREATE);
    }

    public static void cancelArmed(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        int pre = prefs(c).getInt(K_ARMED_PRE, -1);
        if (pre >= 0) {
            PendingIntent pp = PendingIntent.getBroadcast(c, pre, baseIntent(c), flags(false));
            if (pp != null) { am.cancel(pp); pp.cancel(); }
            prefs(c).edit().remove(K_ARMED_PRE).apply();
        }
        int id = prefs(c).getInt(K_ARMED, -1);
        if (id < 0) return;
        PendingIntent p = PendingIntent.getBroadcast(c, id, baseIntent(c), flags(false));
        if (p != null) { am.cancel(p); p.cancel(); }
        prefs(c).edit().remove(K_ARMED).remove(K_ARMED_AT).apply();
    }

    /** Prayer index 0..5 (0 fajr, 2 dhuhr, 3 asr, 4 maghrib, 5 isha) for the adhan screen; -1 for reminders. */
    static int prayerIndex(JSONObject o) {
        if (o.has("pi")) return o.optInt("pi", -1);
        Matcher m = PRAYER_KEY.matcher(o.optString("key"));
        return m.matches() ? Integer.parseInt(m.group(1)) : -1;
    }

    public static synchronized void scheduleNext(Context c) {
        try {
            // Prayer times are REAL instants: their alarm goes off at (time - offset) on the phone clock, so a wrong phone clock does not
            // move the adhan. Reminders (hourly dhikr, hadith, Friday, salawat) are "at HH:MM on the phone" by nature and keep the phone clock.
            long off = TrueTime.offset(c);
            long now = System.currentTimeMillis();
            JSONObject best = null;
            long bestTrig = 0;
            boolean bestCritical = false; // the earliest item is a prayer (adhan / iqama) or its 5-minute early notice
            int total = 0, bad = 0;
            for (String k : new String[] { K_LIST, K_NOTES, K_TEST }) {
                JSONArray a = read(c, k);
                for (int i = 0; i < a.length(); i++) {
                    total++;
                    try { // a single malformed item must never prevent the others from being armed
                        JSONObject o = a.getJSONObject(i);
                        long at = o.getLong("at");
                        o.getInt("id");
                        boolean real = K_LIST.equals(k);
                        long trig = real ? at - off : at;
                        if (real) o.put("clk", true);
                        if (trig > now + 500 && (best == null || trig < bestTrig)) { best = o; bestTrig = trig; bestCritical = real || isPreAdhanId(o.getInt("id")); }
                    } catch (Exception e) { bad++; }
                }
            }
            JSONObject sal = nextSalawat(c, now);
            if (sal != null && (best == null || sal.getLong("at") < bestTrig)) { best = sal; bestTrig = sal.getLong("at"); bestCritical = false; }
            SharedPreferences p = prefs(c);
            int prevId = p.getInt(K_ARMED, -1);
            long prevAt = p.getLong(K_ARMED_AT, 0);
            cancelArmed(c);
            if (best == null) {
                if (prevId >= 0) Diag.log(c, "SCHEDULE", "nothing upcoming - alarm cleared (items=" + total + ", invalid=" + bad + ")");
                return;
            }
            int id = best.getInt("id");
            long at = best.getLong("at");
            Intent in = intentFor(c, best);
            PendingIntent pi = PendingIntent.getBroadcast(c, id, in, flags(true));
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            boolean exact = android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
            boolean viaClock = false;
            long trigger = bestTrig; // phone-clock moment at which the alarm must go off
            // A prayer (adhan, iqama, the 5-minute early notice) is armed as an ALARM-CLOCK alarm: Android never defers those in Doze / battery saver,
            // while setExactAndAllowWhileIdle is throttled to about one alarm per several minutes per app - the early notice fires 5 min before the
            // adhan, so the notice itself (and then the adhan) could be pushed minutes late (or dropped as stale) on phones whose battery optimisation is on.
            if (bestCritical || !exact) {
                try { am.setAlarmClock(new AlarmManager.AlarmClockInfo(trigger, AdhanService.openApp(c)), pi); viaClock = true; }
                catch (Exception e) {
                    if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi);
                    else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi); // last resort: inexact
                }
            } else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi);
            p.edit().putInt(K_ARMED, id).putLong(K_ARMED_AT, at).putLong(K_ARMED_TRIG, trigger).apply();
            /* تحميل مسبق: تنبيه قبل الوقت بـ١٢ ثانية يجهّز المشغّل. لو النظام أجّله، الأذان بيعمل زي الأول من غير أي فرق. */
            int preId = -1;
            try {
                long preTrig = trigger - PRELOAD_LEAD_MS;
                if (bestCritical && best.optBoolean("play", true) && !"iqama".equals(best.optString("ch")) && preTrig > now + 3000) {
                    Intent pin = intentFor(c, best).putExtra("preload", true);
                    preId = id + 9000;
                    PendingIntent ppi = PendingIntent.getBroadcast(c, preId, pin, flags(true));
                    am.setAlarmClock(new AlarmManager.AlarmClockInfo(preTrig, AdhanService.openApp(c)), ppi);
                    Diag.log(c, "PRELOAD_ARM", "key=" + best.optString("key") + " in " + ((preTrig - now) / 1000) + "s");
                }
            } catch (Exception e) { Diag.log(c, "PRELOAD_ARM_ERR", e.toString()); preId = -1; }
            p.edit().putInt(K_ARMED_PRE, preId).apply();
            if (id != prevId || at != prevAt) { // log only real changes so opening the app does not flood the log
                Diag.log(c, "ARM", "key=" + best.optString("key") + " at=" + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(new java.util.Date(at))
                    + (viaClock ? (bestCritical ? " ALARMCLOCK(prayer)" : " ALARMCLOCK(no exact-alarm permission)") : exact ? " exact" : " INEXACT(no exact-alarm permission)") + " clockOffset=" + off + "ms items=" + total + (bad > 0 ? " invalid=" + bad : ""));
            }
        } catch (Exception e) { Diag.log(c, "SCHEDULE_ERR", e.toString()); }
    }

    /** What the system really holds for us: the PendingIntent disappears when the OS drops our alarms (e.g. force-stop). */
    static JSONObject armedInfo(Context c) {
        JSONObject o = new JSONObject();
        try {
            int id = prefs(c).getInt(K_ARMED, -1);
            o.put("armedId", id);
            o.put("armedAt", prefs(c).getLong(K_ARMED_AT, 0));
            o.put("pendingExists", id >= 0 && PendingIntent.getBroadcast(c, id, baseIntent(c), flags(false)) != null);
        } catch (Exception ignored) { }
        return o;
    }

    /** True if this prayer/day key was already handled => the same adhan can never play twice. */
    static synchronized boolean isClaimed(Context c, String key) {
        if (key == null || key.isEmpty()) return false;
        return prefs(c).getString(K_PLAYED, "").contains("|" + key + "|");
    }

    /** Recorded only AFTER the service/notification was really started, so a failed start can be retried by a late alarm. */
    static synchronized void markClaimed(Context c, String key) {
        if (key == null || key.isEmpty()) return;
        SharedPreferences p = prefs(c);
        String last = p.getString(K_PLAYED, "");
        String[] parts = last.split("\\|");
        StringBuilder sb = new StringBuilder("|");
        for (int i = Math.max(0, parts.length - 40); i < parts.length; i++) if (!parts[i].isEmpty()) sb.append(parts[i]).append("|");
        p.edit().putString(K_PLAYED, sb.append(key).append("|").toString()).apply();
    }
}
