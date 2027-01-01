package app.rafiq.muslim;

import android.app.AppOpsManager;
import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.os.Build;
import android.os.Process;
import android.provider.Settings;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * «حارس النت»: how much internet every app used (today / last 7 days / this month, Wi-Fi and mobile data), read from Android's own
 * network statistics. Needs the user to switch on "Usage access" for the app in the phone settings. Never throws.
 */
final class NetUsage {
    static final int MAX_ROWS = 8;
    private static final long TTL = 40000L;

    static final class App {
        int uid; String pkg = "", label = ""; long mob, wifi; boolean blocked;
        long bytes(String net) { return "mob".equals(net) ? mob : "wifi".equals(net) ? wifi : mob + wifi; }
    }

    private static final Object LOCK = new Object();
    private static String cKey = "";
    private static long cAt;
    private static List<App> cApps = new ArrayList<>();
    private static final Map<String, Bitmap> ICONS = new HashMap<>();

    // ------------------------------------------------------------------ permission
    @SuppressWarnings("deprecation")
    static boolean accessOn(Context c) {
        try {
            AppOpsManager ao = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            if (ao == null) return false;
            int mode = Build.VERSION.SDK_INT >= 29
                    ? ao.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName())
                    : ao.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable e) { return false; }
    }

    /** The system screen where the user switches "Usage access" on for this app. */
    static Intent accessIntent(Context c) {
        Intent i = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
        try { i.setData(Uri.parse("package:" + c.getPackageName())); } catch (Throwable ignored) { }
        return i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    static void invalidate() { synchronized (LOCK) { cAt = 0L; } }

    // ------------------------------------------------------------------ statistics
    static long periodStart(String per, long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        if ("week".equals(per)) c.add(Calendar.DAY_OF_YEAR, -6);
        else if ("month".equals(per)) c.set(Calendar.DAY_OF_MONTH, 1);
        return c.getTimeInMillis();
    }

    /** Every app that used the internet in the period (cached for ~40 s). The blocked flag is always current. */
    static List<App> apps(Context c, String per) {
        long now = System.currentTimeMillis();
        List<App> l;
        synchronized (LOCK) {
            if (!(per.equals(cKey) && now - cAt < TTL)) { cApps = query(c, per, now); cKey = per; cAt = now; }
            l = new ArrayList<>(cApps);
        }
        Set<String> bl = NetBlock.blocked(c);
        for (App a : l) a.blocked = bl.contains(a.pkg);
        return l;
    }

    private static List<App> query(Context c, String per, long now) {
        List<App> out = new ArrayList<>();
        if (!accessOn(c)) return out;
        try {
            NetworkStatsManager nsm = (NetworkStatsManager) c.getSystemService(Context.NETWORK_STATS_SERVICE);
            if (nsm == null) return out;
            long from = periodStart(per, now);
            Map<Integer, long[]> m = new HashMap<>();
            collect(nsm, ConnectivityManager.TYPE_MOBILE, from, now, m, 0); // Android 8-9 may report nothing for mobile data without the phone-state permission
            collect(nsm, ConnectivityManager.TYPE_WIFI, from, now, m, 1);
            PackageManager pm = c.getPackageManager();
            for (Map.Entry<Integer, long[]> e : m.entrySet()) {
                long[] v = e.getValue();
                if (v[0] + v[1] <= 0) continue;
                String[] pk = pm.getPackagesForUid(e.getKey());
                if (pk == null || pk.length == 0) continue;
                App a = new App();
                a.uid = e.getKey(); a.pkg = pk[0]; a.mob = v[0]; a.wifi = v[1];
                a.label = labelOf(pm, a.pkg);
                out.add(a);
            }
        } catch (Throwable e) { Diag.log(c, "NET_QUERY", String.valueOf(e)); }
        return out;
    }

    private static void collect(NetworkStatsManager nsm, int type, long from, long to, Map<Integer, long[]> m, int slot) {
        NetworkStats st = null;
        try {
            st = nsm.querySummary(type, null, from, to);
            NetworkStats.Bucket b = new NetworkStats.Bucket();
            while (st.hasNextBucket()) {
                st.getNextBucket(b);
                int uid = b.getUid();
                if (uid < 10000) continue; // system, removed apps, tethering
                long[] v = m.get(uid);
                if (v == null) { v = new long[2]; m.put(uid, v); }
                v[slot] += b.getRxBytes() + b.getTxBytes();
            }
        } catch (Throwable ignored) {
        } finally {
            if (st != null) { try { st.close(); } catch (Throwable ignored) { } }
        }
    }

    static String labelOf(PackageManager pm, String pkg) {
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            String s = String.valueOf(pm.getApplicationLabel(ai));
            return s.isEmpty() ? pkg : s;
        } catch (Throwable e) { return pkg; }
    }

    /** The rows the widget shows, top first: biggest users, then blocked apps that used nothing (so they can be released from the widget). */
    static List<App> rows(Context c, WxCfg cfg) {
        final String net = cfg.nNet;
        List<App> use = new ArrayList<>();
        for (App a : apps(c, cfg.nPer)) if (a.bytes(net) > 0) use.add(a);
        Collections.sort(use, new Comparator<App>() {
            @Override public int compare(App x, App y) { return Long.compare(y.bytes(net), x.bytes(net)); }
        });
        List<App> out = new ArrayList<>();
        for (App a : use) { if (out.size() >= MAX_ROWS) break; out.add(a); }
        if (out.size() < MAX_ROWS) {
            PackageManager pm = c.getPackageManager();
            for (String pkg : NetBlock.blocked(c)) {
                if (out.size() >= MAX_ROWS) break;
                boolean have = false;
                for (App a : out) if (a.pkg.equals(pkg)) { have = true; break; }
                if (have) continue;
                App a = new App();
                a.pkg = pkg; a.label = labelOf(pm, pkg); a.blocked = true;
                out.add(a);
            }
        }
        return out;
    }

    /** Fills the widget's data (real numbers, or illustrative ones in the gallery preview while the permission is off). */
    static void fill(Context c, WxData d, WxCfg cfg, boolean preview) {
        d.nPer = cfg.nPer; d.nNet = cfg.nNet;
        d.nAccess = accessOn(c);
        d.nVpn = NetBlock.vpnReady(c);
        d.nRun = NetBlockService.running;
        d.nBlocked = NetBlock.blocked(c).size();
        d.nRows = new ArrayList<>();
        if (d.nAccess) {
            long mob = 0, wifi = 0;
            for (App a : apps(c, cfg.nPer)) { mob += a.mob; wifi += a.wifi; }
            d.nMob = mob; d.nWifi = wifi;
            d.nTotal = "mob".equals(cfg.nNet) ? mob : "wifi".equals(cfg.nNet) ? wifi : mob + wifi;
            for (App a : rows(c, cfg)) {
                WxData.NetRow r = new WxData.NetRow();
                r.label = a.label; r.bytes = a.bytes(cfg.nNet); r.blocked = a.blocked;
                r.icon = icon(c, a.pkg, 96);
                r.tint = 0x2F6B8F ^ (a.pkg.hashCode() & 0x5F5F5F);
                d.nRows.add(r);
            }
        } else if (preview) {
            WxData sm = WxData.sample(d.now);
            try { // the sample rows borrow the icons of real apps installed on this phone
                PackageManager pm = c.getPackageManager();
                List<ResolveInfo> la = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
                for (int i = 0; i < sm.nRows.size() && i < la.size(); i++) sm.nRows.get(i).icon = icon(c, la.get(i).activityInfo.packageName, 96);
            } catch (Throwable ignored) { }
            d.nSample = true; d.nRows = sm.nRows; d.nTotal = sm.nTotal; d.nMob = sm.nMob; d.nWifi = sm.nWifi; d.nBlocked = sm.nBlocked; d.nRun = true; d.nVpn = true;
        }
    }

    // ------------------------------------------------------------------ icons
    static Bitmap icon(Context c, String pkg, int px) {
        String k = pkg + "@" + px;
        synchronized (ICONS) { Bitmap b = ICONS.get(k); if (b != null) return b; }
        try {
            Drawable d;
            try { d = c.getPackageManager().getApplicationIcon(pkg); } catch (Throwable e) { d = c.getPackageManager().getDefaultActivityIcon(); } // never an empty circle
            Bitmap bm = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bm);
            d.setBounds(0, 0, px, px);
            d.draw(cv);
            synchronized (ICONS) { if (ICONS.size() > 150) ICONS.clear(); ICONS.put(k, bm); }
            return bm;
        } catch (Throwable e) { return null; }
    }

    private static String png64(Bitmap b) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        return "data:image/png;base64," + Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP);
    }

    // ------------------------------------------------------------------ for the app's settings page (JS bridge)
    static JSONObject status(Context c) {
        JSONObject o = new JSONObject();
        try {
            o.put("nAccess", accessOn(c)).put("nVpn", NetBlock.vpnReady(c)).put("nBlocked", NetBlock.blocked(c).size()).put("nRun", NetBlockService.running);
        } catch (Throwable ignored) { }
        return o;
    }

    /** Icons (read from the phone itself, no internet needed) for a list of packages: {"nIcons": {pkg: dataUrl}}. */
    static JSONObject iconsJson(Context c, JSONArray pk) {
        JSONObject out = new JSONObject(), o = new JSONObject();
        try {
            for (int i = 0; pk != null && i < pk.length() && i < 60; i++) {
                String p = pk.optString(i, "");
                Bitmap b = p.isEmpty() ? null : icon(c, p, 48);
                if (b != null) o.put(p, png64(b));
            }
            out.put("nIcons", o);
        } catch (Throwable ignored) { }
        return out;
    }

    /** Every app the user may want to cut: those that used data, plus every app with a launcher icon, plus anything already blocked. */
    static JSONObject appsJson(Context c, String per, String net) {
        JSONObject out = status(c);
        try {
            PackageManager pm = c.getPackageManager();
            Map<String, App> m = new LinkedHashMap<>();
            if (accessOn(c)) for (App a : apps(c, per)) m.put(a.pkg, a);
            Intent li = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            for (ResolveInfo ri : pm.queryIntentActivities(li, 0)) {
                String pkg = ri.activityInfo.packageName;
                if (m.containsKey(pkg)) continue;
                App a = new App(); a.pkg = pkg; a.label = String.valueOf(ri.loadLabel(pm));
                m.put(pkg, a);
            }
            Set<String> bl = NetBlock.blocked(c);
            for (String pkg : bl) if (!m.containsKey(pkg)) { App a = new App(); a.pkg = pkg; a.label = labelOf(pm, pkg); m.put(pkg, a); }
            m.remove(c.getPackageName());
            List<App> l = new ArrayList<>(m.values());
            final String nt = net;
            for (App a : l) a.blocked = bl.contains(a.pkg);
            Collections.sort(l, new Comparator<App>() {
                @Override public int compare(App x, App y) {
                    int r = Long.compare(y.bytes(nt), x.bytes(nt));
                    return r != 0 ? r : x.label.compareToIgnoreCase(y.label);
                }
            });
            JSONArray arr = new JSONArray();
            int i = 0;
            for (App a : l) {
                if (i >= 400) break;
                JSONObject o = new JSONObject().put("p", a.pkg).put("l", a.label).put("b", a.bytes(net)).put("k", a.blocked);
                if (i < 24) { Bitmap ic = icon(c, a.pkg, 48); if (ic != null) o.put("i", png64(ic)); } // the rest are fetched by the page in chunks (netIcons)
                arr.put(o);
                i++;
            }
            out.put("nApps", arr);
        } catch (Throwable e) { Diag.log(c, "NET_APPS", String.valueOf(e)); }
        return out;
    }
}
