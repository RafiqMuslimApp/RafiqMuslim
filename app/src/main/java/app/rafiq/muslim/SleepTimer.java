package app.rafiq.muslim;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONObject;

/**
 * "مؤقّت النوم": stops the Quran recitation (TilawaService), the radio (RadioService) and whatever the page is playing
 * when the chosen time is over - also with the screen off, the app closed and the phone in Doze (system alarms, like the adhan).
 *
 * Two alarms: FADE (start lowering the volume `fade` seconds before the end) and STOP (the end; also the safety net if the fade never ran).
 * Optional "finish the current surah": at the end the recitation is not cut, it stops when the surah that is playing ends.
 * The adhan, reminders and voice services are never touched.
 */
public final class SleepTimer {
    private static final String K_END = "sl_end", K_TOTAL = "sl_total", K_FADE = "sl_fade", K_SURAH = "sl_surah";
    static final String A_STOP = "app.rafiq.muslim.SLEEP_STOP", A_FADE = "app.rafiq.muslim.SLEEP_FADE";
    private static final int RC_STOP = 7411, RC_FADE = 7412;
    static final int MAX_MIN = 720;

    private SleepTimer() { }

    private static SharedPreferences p(Context c) { return WidgetData.prefs(c); }

    private static PendingIntent pi(Context c, String action, int rc, boolean create) {
        Intent i = new Intent(c, Receiver.class).setAction(action);
        int fl = PendingIntent.FLAG_IMMUTABLE | (create ? PendingIntent.FLAG_UPDATE_CURRENT : PendingIntent.FLAG_NO_CREATE);
        return PendingIntent.getBroadcast(c, rc, i, fl);
    }

    private static void arm(Context c, String action, int rc, long when) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            PendingIntent pend = pi(c, action, rc, true);
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pend);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pend);
        } catch (Throwable t) { Diag.log(c, "SLEEP_ARM", String.valueOf(t)); }
    }

    private static void disarm(Context c) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            int[] rcs = { RC_STOP, RC_FADE };
            String[] acts = { A_STOP, A_FADE };
            for (int k = 0; k < 2; k++) {
                PendingIntent old = pi(c, acts[k], rcs[k], false);
                if (old != null) { am.cancel(old); old.cancel(); }
            }
        } catch (Throwable t) { Diag.log(c, "SLEEP_DISARM", String.valueOf(t)); }
    }

    /** Starts (or restarts) the timer. */
    static JSONObject start(Context c, int minutes, int fadeSec, boolean finishSurah) {
        minutes = Math.max(1, Math.min(MAX_MIN, minutes));
        fadeSec = Math.max(0, Math.min(120, fadeSec));
        disarm(c);
        TilawaService.sleepReset();
        RadioService.sleepReset();
        long now = System.currentTimeMillis(), end = now + minutes * 60_000L;
        p(c).edit().putLong(K_END, end).putLong(K_TOTAL, minutes * 60_000L).putInt(K_FADE, fadeSec).putBoolean(K_SURAH, finishSurah).apply();
        schedule(c, end, fadeSec, finishSurah, now);
        return state(c);
    }

    private static void schedule(Context c, long end, int fadeSec, boolean finishSurah, long now) {
        arm(c, A_STOP, RC_STOP, end);
        // In "finish the surah" mode only the radio fades; the recitation is left alone until the surah ends.
        if (fadeSec > 0) {
            long f = end - fadeSec * 1000L;
            if (f > now + 1500L) arm(c, A_FADE, RC_FADE, f);
        }
    }

    /** Adds minutes to a running timer. */
    static JSONObject extend(Context c, int minutes) {
        SharedPreferences sp = p(c);
        long end = sp.getLong(K_END, 0), now = System.currentTimeMillis();
        if (end <= now) return state(c);
        disarm(c);
        TilawaService.sleepReset();
        RadioService.sleepReset();
        long add = Math.max(1, minutes) * 60_000L, ne = Math.min(end + add, now + MAX_MIN * 60_000L);
        long total = sp.getLong(K_TOTAL, 0) + (ne - end);
        sp.edit().putLong(K_END, ne).putLong(K_TOTAL, total).apply();
        schedule(c, ne, sp.getInt(K_FADE, 0), sp.getBoolean(K_SURAH, false), now);
        return state(c);
    }

    /** Changes the options (fade seconds, finish-the-surah) of a running timer without moving its end. */
    static JSONObject update(Context c, int fadeSec, boolean finishSurah) {
        SharedPreferences sp = p(c);
        long end = sp.getLong(K_END, 0), now = System.currentTimeMillis();
        if (end <= now) return state(c);
        fadeSec = Math.max(0, Math.min(120, fadeSec));
        disarm(c);
        TilawaService.sleepReset();
        RadioService.sleepReset();
        sp.edit().putInt(K_FADE, fadeSec).putBoolean(K_SURAH, finishSurah).apply();
        schedule(c, end, fadeSec, finishSurah, now);
        return state(c);
    }

    static void cancel(Context c) {
        disarm(c);
        p(c).edit().remove(K_END).remove(K_TOTAL).remove(K_FADE).remove(K_SURAH).apply();
        TilawaService.sleepReset(); // bring the volume back if the fade had started
        RadioService.sleepReset();
    }

    /** {on, end, total, fade, surah, left, exact}. A stale entry (alarm lost, e.g. a reboot) is cleared. */
    static JSONObject state(Context c) {
        JSONObject o = new JSONObject();
        try {
            SharedPreferences sp = p(c);
            long end = sp.getLong(K_END, 0), now = System.currentTimeMillis();
            if (end > 0 && end < now - 5000L) { sp.edit().remove(K_END).remove(K_TOTAL).remove(K_FADE).remove(K_SURAH).apply(); end = 0; }
            boolean on = end > now - 5000L && end > 0;
            o.put("on", on);
            o.put("end", on ? end : 0);
            o.put("total", on ? sp.getLong(K_TOTAL, 0) : 0);
            o.put("fade", sp.getInt(K_FADE, 0));
            o.put("surah", sp.getBoolean(K_SURAH, false));
            o.put("now", now);
            boolean exact = true;
            try {
                AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
                exact = Build.VERSION.SDK_INT < 31 || (am != null && am.canScheduleExactAlarms());
            } catch (Throwable ignored) { }
            o.put("exact", exact);
        } catch (Exception ignored) { }
        return o;
    }

    private static void fire(Context c) {
        SharedPreferences sp = p(c);
        boolean surah = sp.getBoolean(K_SURAH, false);
        sp.edit().remove(K_END).remove(K_TOTAL).remove(K_FADE).remove(K_SURAH).apply();
        disarm(c);
        boolean waiting = TilawaService.sleepStop(surah); // true: the recitation is allowed to finish its surah
        RadioService.sleepStop();
        Diag.log(c, "SLEEP_FIRED", "surah-wait=" + waiting);
        MainActivity.sleepPush("{\"ev\":\"fired\",\"wait\":" + waiting + "}");
    }

    private static void fade(Context c) {
        SharedPreferences sp = p(c);
        long end = sp.getLong(K_END, 0), left = end - System.currentTimeMillis();
        if (end <= 0 || left < 800) return;
        if (!sp.getBoolean(K_SURAH, false)) TilawaService.sleepFade(left);
        RadioService.sleepFade(left);
        MainActivity.sleepPush("{\"ev\":\"fade\"}");
    }

    /** Alarm receiver (app closed / screen off / Doze). */
    public static class Receiver extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent in) {
            try {
                String a = in == null ? null : in.getAction();
                if (A_STOP.equals(a)) fire(c);
                else if (A_FADE.equals(a)) fade(c);
            } catch (Throwable t) { Diag.log(c, "SLEEP_ERR", String.valueOf(t)); }
        }
    }
}
