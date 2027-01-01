package app.rafiq.muslim;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * The real time, independent of the phone's clock.
 *
 * Prayer times are absolute instants (UTC epoch), but an alarm fires when the PHONE clock reaches that number - so a phone whose
 * clock is wrong (manual time, automatic time off, drift, a bad battery-saver "sync") plays the adhan early or late. This class asks
 * network time servers (SNTP, then the HTTPS "Date" header as a fallback), anchors the answer to the monotonic clock
 * (SystemClock.elapsedRealtime, which nobody can change), and gives:
 *   now(c)    = the real time right now
 *   offset(c) = real time - phone clock (ms)
 * The scheduler arms the alarm at (prayer time - offset), so it goes off at the true prayer time on every phone.
 * Without any successful sync (never online) the offset is 0 and everything behaves exactly as before.
 */
final class TrueTime {
    private static final String PREFS = "truetime";
    private static final String K_TRUE = "trueAt", K_ELAPSED = "elapsedAt", K_WALL = "wallAt", K_BOOT = "boot", K_SYNCED = "syncedWall", K_SRC = "src";
    private static final long NTP_EPOCH_DELTA = 2208988800L; // 1900 -> 1970, seconds
    private static final String[] NTP = { "time.google.com", "time.cloudflare.com", "pool.ntp.org", "time.android.com", "time.windows.com", "time.apple.com" };
    private static final String[] HTTPS = { "https://www.google.com/generate_204", "https://www.cloudflare.com/cdn-cgi/trace", "https://www.apple.com/library/test/success.html" };
    private static final long MAX_AGE_AFTER_REBOOT = 14L * 24 * 3600 * 1000;

    private TrueTime() { }

    private static SharedPreferences p(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    private static int bootCount(Context c) {
        try { return Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, -1); } catch (Throwable e) { return -1; }
    }

    /** True when a network time was obtained at least once. */
    static boolean hasSync(Context c) { return p(c).contains(K_TRUE); }

    /** Wall-clock time of the last successful sync (0 = never). */
    static long lastSync(Context c) { return p(c).getLong(K_SYNCED, 0); }

    /**
     * real time - phone clock, in ms. Within one boot it is computed from the monotonic clock, so it stays exact even if the user
     * (or the system) changes the phone clock afterwards. After a reboot the last known difference is used until the next sync.
     */
    static long offset(Context c) {
        try {
            if (!p(c).contains(K_TRUE)) return 0;
            if (!isOnline(c)) return 0; // offline: the phone's own clock decides, as usual
            Long v = stored(c);
            return v == null ? 0 : v;
        } catch (Exception e) { return 0; }
    }

    /**
     * The difference (real time - phone clock, ms) kept from the last sync, whether or not the phone is online right now.
     * null when there was never a sync or it is too old to trust. Used by offset() and by the time-status screen.
     */
    static Long stored(Context c) {
        try {
            SharedPreferences s = p(c);
            if (!s.contains(K_TRUE)) return null;
            long trueAt = s.getLong(K_TRUE, 0), elAt = s.getLong(K_ELAPSED, 0), wallAt = s.getLong(K_WALL, 0);
            long el = SystemClock.elapsedRealtime(), wall = System.currentTimeMillis();
            int boot = s.getInt(K_BOOT, -1), nowBoot = bootCount(c);
            boolean sameBoot = el >= elAt && (boot == nowBoot || boot < 0 || nowBoot < 0);
            if (sameBoot) return (trueAt + (el - elAt)) - wall;
            if (wall - s.getLong(K_SYNCED, wallAt) > MAX_AGE_AFTER_REBOOT || wall < s.getLong(K_SYNCED, wallAt) - 3600000L) return null; // too old to trust
            return trueAt - wallAt;
        } catch (Exception e) { return null; }
    }

    /** True while the prayer alarms follow the network clock: a sync exists, the phone is online and the stored time is still trusted. */
    static boolean usingNetwork(Context c) {
        try { return p(c).contains(K_TRUE) && isOnline(c) && stored(c) != null; } catch (Exception e) { return false; }
    }

    /** True while the phone has a working internet connection (the network clock is only trusted then). */
    static boolean isOnline(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true; // cannot tell: keep the synced time
            Network n = cm.getActiveNetwork();
            if (n == null) return false;
            NetworkCapabilities nc = cm.getNetworkCapabilities(n);
            return nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        } catch (Throwable e) { return true; }
    }

    /** True once when the online/offline state differs from the one the alarm was last armed for (then the alarm must be armed again). */
    static boolean onlineChanged(Context c) {
        boolean now = isOnline(c);
        SharedPreferences s = p(c);
        boolean was = s.getBoolean("online", now);
        if (was != now) { s.edit().putBoolean("online", now).apply(); return true; }
        s.edit().putBoolean("online", now).apply();
        return false;
    }

    private static ConnectivityManager.NetworkCallback cb;
    /** While the app process lives: connection gained / lost -> arm the next adhan on the right clock at once. */
    static synchronized void watch(final Context c0) {
        if (cb != null) return;
        try {
            final Context c = c0.getApplicationContext();
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return;
            cb = new ConnectivityManager.NetworkCallback() {
                private void chg() { new Thread(new Runnable() { @Override public void run() {
                    try { if (onlineChanged(c)) { if (isOnline(c)) syncIfStale(c, 10L * 60 * 1000); AdhanScheduler.scheduleNext(c); } } catch (Throwable ignored) { } } }).start(); }
                @Override public void onAvailable(Network n) { chg(); }
                @Override public void onLost(Network n) { chg(); }
                @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities nc) { chg(); }
            };
            cm.registerDefaultNetworkCallback(cb);
        } catch (Throwable e) { cb = null; }
    }

    static long now(Context c) { return System.currentTimeMillis() + offset(c); }

    // ------------------------------------------------------------------ sync (blocking: never call on the main thread)

    private static final class Sample {
        final long trueAtRecv, elapsedAtRecv, rtt; final String src;
        Sample(long t, long e, long r, String s) { trueAtRecv = t; elapsedAtRecv = e; rtt = r; src = s; }
        /** The value of (real time - monotonic clock): equal for every correct sample whatever the moment it was taken. */
        long base() { return trueAtRecv - elapsedAtRecv; }
    }

    /**
     * Asks the time servers and stores the result. Returns true when a trustworthy time was obtained.
     * If the new offset differs from the previous one by more than 400 ms the alarm is re-armed at once.
     */
    static boolean sync(Context c) {
        long before = offset(c);
        List<Sample> got = new ArrayList<>();
        for (String h : NTP) {
            Sample s = ntp(h);
            if (s != null) got.add(s);
            if (got.size() >= 3) break;
        }
        if (got.size() < 2) { // UDP blocked on this network: use HTTPS for the missing samples
            for (String u : HTTPS) {
                Sample s = https(u);
                if (s != null) got.add(s);
                if (got.size() >= 3) break;
            }
        }
        if (got.isEmpty()) { Diag.log(c, "TIMESYNC_FAIL", "no time server reachable"); return false; }
        Collections.sort(got, new java.util.Comparator<Sample>() { @Override public int compare(Sample a, Sample b) { return Long.compare(a.base(), b.base()); } });
        Sample pick = got.get(got.size() / 2); // median: one wrong server cannot move the result
        if (got.size() >= 2) { // keep only samples that agree with the median (2 s), prefer the one with the shortest round trip
            Sample best = null;
            for (Sample s : got) if (Math.abs(s.base() - pick.base()) <= 2000 && (best == null || s.rtt < best.rtt)) best = s;
            if (best != null) pick = best;
        }
        long wall = System.currentTimeMillis();
        long el = SystemClock.elapsedRealtime();
        long trueNow = pick.base() + el;
        p(c).edit().putLong(K_TRUE, trueNow).putLong(K_ELAPSED, el).putLong(K_WALL, wall).putInt(K_BOOT, bootCount(c))
            .putLong(K_SYNCED, wall).putString(K_SRC, pick.src).apply();
        long after = trueNow - wall;
        Diag.log(c, "TIMESYNC", "real time minus phone clock = " + after + " ms (the alarm is shifted by this) via " + pick.src + " rtt=" + pick.rtt + "ms samples=" + got.size());
        if (Math.abs(after - before) > 400) AdhanScheduler.scheduleNext(c);
        return true;
    }

    /** Sync unless a recent one exists. */
    static void syncIfStale(Context c, long maxAgeMs) {
        long last = lastSync(c), wall = System.currentTimeMillis();
        long el = SystemClock.elapsedRealtime(), elAt = p(c).getLong(K_ELAPSED, 0);
        boolean fresh = hasSync(c) && el >= elAt && (el - elAt) < maxAgeMs && last > 0;
        if (!fresh) sync(c);
    }

    // ------------------------------------------------------------------ SNTP (RFC 4330)

    private static Sample ntp(String host) {
        DatagramSocket sock = null;
        try {
            InetAddress addr = InetAddress.getByName(host);
            sock = new DatagramSocket();
            sock.setSoTimeout(3500);
            byte[] buf = new byte[48];
            buf[0] = 0x1B; // LI=0, VN=3, mode=3 (client)
            DatagramPacket req = new DatagramPacket(buf, buf.length, addr, 123);
            long t0 = SystemClock.elapsedRealtime();
            sock.send(req);
            DatagramPacket resp = new DatagramPacket(new byte[48], 48);
            sock.receive(resp);
            long t3 = SystemClock.elapsedRealtime();
            byte[] r = resp.getData();
            int li = (r[0] >> 6) & 3, mode = r[0] & 7, stratum = r[1] & 0xFF;
            if (li == 3 || mode != 4 || stratum == 0 || stratum > 15) return null; // unsynchronised / kiss-of-death / wrong packet
            long recv = ts(r, 32), xmit = ts(r, 40);
            if (xmit == 0 || recv == 0) return null;
            long serverBusy = xmit - recv;
            long rtt = (t3 - t0) - serverBusy;
            if (rtt < 0 || rtt > 6000) return null;
            long trueAtRecv = xmit + rtt / 2; // real time at the moment the answer arrived
            return new Sample(trueAtRecv, t3, rtt, "ntp:" + host);
        } catch (Throwable e) {
            return null;
        } finally {
            if (sock != null) { try { sock.close(); } catch (Throwable ignored) { } }
        }
    }

    /** NTP 64-bit timestamp at offset -> unix milliseconds (0 when empty). */
    private static long ts(byte[] b, int o) {
        long sec = 0, frac = 0;
        for (int i = 0; i < 4; i++) sec = (sec << 8) | (b[o + i] & 0xFF);
        for (int i = 4; i < 8; i++) frac = (frac << 8) | (b[o + i] & 0xFF);
        if (sec == 0 && frac == 0) return 0;
        // era 0 ends in 2036: a value with the top bit clear means era 1
        long unixSec = ((sec & 0x80000000L) == 0) ? sec + 4294967296L - NTP_EPOCH_DELTA : sec - NTP_EPOCH_DELTA;
        return unixSec * 1000L + (frac * 1000L >> 32);
    }

    // ------------------------------------------------------------------ HTTPS "Date" header (accuracy about +-1 s)

    private static Sample https(String url) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestMethod("HEAD");
            c.setConnectTimeout(4500);
            c.setReadTimeout(4500);
            c.setUseCaches(false);
            c.setInstanceFollowRedirects(false);
            long t0 = SystemClock.elapsedRealtime();
            c.getResponseCode();
            long t3 = SystemClock.elapsedRealtime();
            String d = c.getHeaderField("Date");
            if (d == null) return null;
            SimpleDateFormat f = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("GMT"));
            Date date = f.parse(d);
            if (date == null) return null;
            long rtt = t3 - t0;
            if (rtt > 8000) return null;
            // the header holds whole seconds: the real time lies in [date, date+1s); +500 ms centres it, half the round trip is the delay back
            return new Sample(date.getTime() + 500 + rtt / 2, t3, rtt, "https:" + url.substring(8, url.indexOf('/', 8)));
        } catch (Throwable e) {
            return null;
        } finally {
            if (c != null) { try { c.disconnect(); } catch (Throwable ignored) { } }
        }
    }
}
