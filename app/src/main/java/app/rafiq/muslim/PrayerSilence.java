package app.rafiq.muslim;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Optional "silence the phone while praying". The page sends the quiet windows (start / end in ms, one per prayer, 30 days ahead)
 * and the mode; this class puts the phone into "do not disturb" (alarms still ring) or plain vibrate when a window starts and puts
 * it back when the window ends. Local only; nothing leaves the phone.
 *
 * Safety rules: it only changes the phone when it is in the normal state (it never overrides a stricter mode the person already
 * chose), and it restores only if the phone is still in the state this class set (if the person changed it by hand meanwhile,
 * their choice wins). One alarm at the next boundary (window start or end) drives everything; reboot re-evaluates it.
 */
final class PrayerSilence {
    private static final String PREFS = "rafiq_silence";
    private static final int RC = 7301;
    static final String MODE_DND = "dnd", MODE_VIB = "vib";
    private PrayerSilence() { }
    private static volatile boolean held = false; // the iqama clip is playing: stay out of quiet until it ends

    /** Lifts our own quiet mode while the iqama plays (true), then applies the windows again (false). */
    static synchronized void hold(Context c, boolean on) {
        if (held == on) return;
        held = on;
        tick(c);
    }

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences(PREFS, 0); }

    static boolean access(Context c) {
        try { NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE); return nm != null && nm.isNotificationPolicyAccessGranted(); }
        catch (Throwable t) { return false; }
    }

    static JSONObject status(Context c) {
        JSONObject o = new JSONObject();
        try { o.put("access", access(c)).put("on", sp(c).getBoolean("on", false)).put("active", sp(c).getBoolean("active", false)).put("mode", sp(c).getString("mode", MODE_DND)); } catch (Exception ignored) { }
        return o;
    }

    /** Saves the settings + the quiet windows ([{s,e}] in ms) and applies them right away. */
    static void set(Context c, boolean on, String mode, JSONArray items) {
        sp(c).edit().putBoolean("on", on).putString("mode", MODE_VIB.equals(mode) ? MODE_VIB : MODE_DND)
                .putString("win", items == null ? "[]" : items.toString()).apply();
        tick(c);
    }

    /** Puts the phone in / out of quiet as the clock says and arms the alarm of the next boundary. */
    static synchronized void tick(Context c) {
        try {
            SharedPreferences p = sp(c);
            long now = System.currentTimeMillis(), curEnd = 0, nextStart = Long.MAX_VALUE;
            boolean on = p.getBoolean("on", false);
            if (on) {
                JSONArray w = new JSONArray(p.getString("win", "[]"));
                for (int i = 0; i < w.length(); i++) {
                    JSONObject x = w.optJSONObject(i); if (x == null) continue;
                    long s = x.optLong("s"), e = x.optLong("e");
                    if (e <= now || e <= s) continue;
                    if (s <= now) curEnd = Math.max(curEnd, e); else nextStart = Math.min(nextStart, s);
                }
            }
            boolean dnd = !MODE_VIB.equals(p.getString("mode", MODE_DND));
            boolean inside = !held && on && curEnd > 0 && (!dnd || access(c));
            boolean active = p.getBoolean("active", false);
            if (active && !dnd != MODE_VIB.equals(p.getString("amode", MODE_DND))) { release(c); active = false; } // the mode was changed while quiet: undo the old one first
            if (inside && !active) engage(c, dnd);
            else if (!inside && active) release(c);
            long next = inside ? curEnd : (on && nextStart != Long.MAX_VALUE ? nextStart : 0);
            arm(c, next);
        } catch (Throwable t) { Diag.log(c, "SILENCE_ERR", String.valueOf(t)); }
    }

    private static void engage(Context c, boolean dnd) {
        SharedPreferences.Editor e = sp(c).edit();
        try {
            if (dnd) {
                NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
                int prev = nm.getCurrentInterruptionFilter();
                if (prev != NotificationManager.INTERRUPTION_FILTER_ALL && prev != NotificationManager.INTERRUPTION_FILTER_UNKNOWN) return; // already quiet by the person's own choice: leave it alone
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS); // alarms still ring
            } else {
                AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
                if (am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return;
                am.setRingerMode(AudioManager.RINGER_MODE_VIBRATE);
            }
            e.putBoolean("active", true).putString("amode", dnd ? MODE_DND : MODE_VIB).apply();
        } catch (Throwable t) { Diag.log(c, "SILENCE_ENGAGE", String.valueOf(t)); }
    }

    private static void release(Context c) {
        try {
            if (MODE_VIB.equals(sp(c).getString("amode", MODE_DND))) {
                AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
                if (am.getRingerMode() == AudioManager.RINGER_MODE_VIBRATE) am.setRingerMode(AudioManager.RINGER_MODE_NORMAL); // still the state we set
            } else {
                NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm.getCurrentInterruptionFilter() == NotificationManager.INTERRUPTION_FILTER_ALARMS) nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
            }
        } catch (Throwable t) { Diag.log(c, "SILENCE_RELEASE", String.valueOf(t)); }
        sp(c).edit().putBoolean("active", false).apply();
    }

    private static void arm(Context c, long at) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, RC, new Intent(c, Receiver.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            if (at <= 0) { am.cancel(pi); return; }
            long t = at + 400; // just past the boundary
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
            else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
        } catch (Throwable t) { Diag.log(c, "SILENCE_ARM", String.valueOf(t)); }
    }

    public static class Receiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent in) { tick(ctx.getApplicationContext()); }
    }
}
