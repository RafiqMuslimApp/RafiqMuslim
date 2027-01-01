package app.rafiq.muslim;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructPollfd;

import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * «حارس النت»: a local VPN that carries ONLY the blocked apps (addAllowedApplication) and swallows everything they send, so those
 * apps have no internet (Wi-Fi and mobile data) while every other app keeps its normal connection. Nothing leaves the phone.
 */
public class NetBlockService extends VpnService {
    static final String A_SYNC = "app.rafiq.muslim.NET_SYNC", A_TOGGLE = "app.rafiq.muslim.NET_TOGGLE";
    static volatile boolean running;

    private ParcelFileDescriptor tun;
    private AtomicBoolean live;
    private Thread reader;

    @Override public int onStartCommand(Intent in, int flags, int startId) {
        try {
            if (in != null && A_TOGGLE.equals(in.getAction())) { // a tap on a row of the widget
                String pkg = in.getStringExtra("pkg");
                if (pkg != null && !pkg.isEmpty()) NetBlock.set(this, pkg, !NetBlock.blocked(this).contains(pkg));
            }
            NetUsage.invalidate();
            rebuild();
            WxWidget.pushAll(this);
        } catch (Throwable e) { Diag.log(this, "NET_SVC", String.valueOf(e)); }
        return START_STICKY;
    }

    private synchronized void rebuild() {
        closeTun();
        Set<String> set = NetBlock.blocked(this);
        if (set.isEmpty()) { running = false; stopSelf(); return; }
        Builder b = new Builder().setSession("حارس النت")
                .addAddress("10.111.222.1", 32).addRoute("0.0.0.0", 0)
                .addAddress("fd11:2233:4455::1", 128).addRoute("::", 0)
                .setBlocking(false);
        int n = 0;
        for (String pkg : set) {
            try { b.addAllowedApplication(pkg); n++; } catch (PackageManager.NameNotFoundException ignored) { } // an app that was uninstalled
        }
        if (n == 0) { running = false; stopSelf(); return; } // never start without an allow-list: that would capture EVERY app
        try { tun = b.establish(); } catch (Throwable e) { tun = null; Diag.log(this, "NET_EST", String.valueOf(e)); }
        if (tun == null) { running = false; stopSelf(); return; } // consent missing / revoked
        running = true;
        final ParcelFileDescriptor fd = tun;
        final AtomicBoolean on = new AtomicBoolean(true);
        live = on;
        reader = new Thread(() -> drain(fd, on), "net-block");
        reader.setDaemon(true);
        reader.start();
    }

    /** Reads and throws away every packet the blocked apps send, so they never wait on a full queue (they just never get an answer). */
    private static void drain(ParcelFileDescriptor fd, AtomicBoolean on) {
        byte[] buf = new byte[32768];
        StructPollfd[] pf = {new StructPollfd()};
        pf[0].fd = fd.getFileDescriptor();
        pf[0].events = (short) OsConstants.POLLIN;
        while (on.get()) {
            try {
                pf[0].revents = 0;
                Os.poll(pf, 500);
                if ((pf[0].revents & OsConstants.POLLIN) != 0) Os.read(fd.getFileDescriptor(), buf, 0, buf.length);
            } catch (Throwable e) {
                if (!on.get()) return;
                try { Thread.sleep(50); } catch (InterruptedException ie) { return; }
            }
        }
    }

    private void closeTun() {
        if (live != null) live.set(false);
        try { if (reader != null) reader.join(900); } catch (InterruptedException ignored) { }
        reader = null; live = null;
        try { if (tun != null) tun.close(); } catch (Throwable ignored) { }
        tun = null;
    }

    @Override public void onRevoke() { // the user turned the VPN off in the system, or another VPN app took over
        closeTun();
        running = false;
        try { WxWidget.pushAll(this); } catch (Throwable ignored) { }
        stopSelf();
        super.onRevoke();
    }

    @Override public void onDestroy() {
        closeTun();
        running = false;
        try { WxWidget.pushAll(this); } catch (Throwable ignored) { }
        super.onDestroy();
    }
}
