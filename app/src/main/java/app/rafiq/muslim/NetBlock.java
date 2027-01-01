package app.rafiq.muslim;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.VpnService;

import org.json.JSONArray;

import java.util.LinkedHashSet;
import java.util.Set;

/** «حارس النت»: the list of apps whose internet is cut, and the switch that starts / stops the local blocking VPN (NetBlockService). */
final class NetBlock {
    static final String PREFS = "net_guard", K_BLOCKED = "blocked";
    private static long lastRestore;

    static SharedPreferences p(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static synchronized Set<String> blocked(Context c) {
        Set<String> out = new LinkedHashSet<>();
        try {
            JSONArray a = new JSONArray(p(c).getString(K_BLOCKED, "[]"));
            for (int i = 0; i < a.length(); i++) { String s = a.optString(i, ""); if (!s.isEmpty()) out.add(s); }
        } catch (Exception ignored) { }
        return out;
    }

    /** Adds / removes one package. The app itself can never be blocked. Returns false when nothing changed. */
    static synchronized boolean set(Context c, String pkg, boolean on) {
        if (pkg == null || pkg.isEmpty() || pkg.equals(c.getPackageName())) return false;
        Set<String> s = blocked(c);
        boolean changed = on ? s.add(pkg) : s.remove(pkg);
        if (changed) p(c).edit().putString(K_BLOCKED, new JSONArray(s).toString()).apply();
        return changed;
    }

    /** True once the user has accepted the system's one-time "connection request" for this app. */
    static boolean vpnReady(Context c) {
        try { return VpnService.prepare(c) == null; } catch (Throwable e) { return false; }
    }

    /** Makes the VPN match the saved list: starts / refreshes it, or stops it when nothing is blocked. */
    static void apply(Context c) {
        try {
            if (blocked(c).isEmpty()) c.stopService(new Intent(c, NetBlockService.class));
            else c.startService(new Intent(c, NetBlockService.class).setAction(NetBlockService.A_SYNC));
        } catch (Throwable e) { Diag.log(c, "NET_APPLY", String.valueOf(e)); }
    }

    /** After a reboot / app restart: brings the blocking back (at most once a minute, so a refused start can never loop with the widget redraw). */
    static void restoreSoon(Context c) {
        long now = System.currentTimeMillis();
        if (now - lastRestore < 60000L) return;
        lastRestore = now;
        if (!blocked(c).isEmpty() && !NetBlockService.running && vpnReady(c)) apply(c);
    }
}
