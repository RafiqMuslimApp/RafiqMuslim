package app.rafiq.muslim;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Small persistent event log (last {@value #MAX} lines). Every step of the alarm -> receiver -> service -> sound chain writes
 * here, so a silent failure can be diagnosed from the phone (no PC needed). Stores only event names and times - no location.
 */
final class Diag {
    private static final String PREFS = "adhan_diag", K = "log";
    private static final int MAX = 80;

    private Diag() { }

    static synchronized void log(Context c, String tag, String msg) {
        Log.i("RafiqAdhan", tag + " | " + msg);
        try {
            SharedPreferences p = c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            String old = p.getString(K, "");
            String line = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()) + " | " + tag + " | " + msg;
            String[] parts = old.isEmpty() ? new String[0] : old.split("\n");
            StringBuilder sb = new StringBuilder();
            for (int i = Math.max(0, parts.length - (MAX - 1)); i < parts.length; i++) sb.append(parts[i]).append('\n');
            p.edit().putString(K, sb.append(line).toString()).apply();
        } catch (Exception ignored) { }
    }

    static synchronized String read(Context c) {
        try { return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(K, ""); }
        catch (Exception e) { return ""; }
    }

    static synchronized void clear(Context c) {
        try { c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(K).apply(); }
        catch (Exception ignored) { }
    }
}
