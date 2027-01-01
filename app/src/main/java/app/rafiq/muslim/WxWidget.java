package app.rafiq.muslim;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.View;
import android.os.Bundle;
import android.widget.RemoteViews;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * "Styled" widgets: one provider, many looks. Each placed widget has its own settings (WxStore) and is drawn as a bitmap of its
 * real size, so the user can resize it to ANY size and it is laid out again for that size.
 */
public class WxWidget extends AppWidgetProvider {
    static final String ACTION_TICK = "app.rafiq.muslim.WX_TICK";
    static final String A_TB_TAP = "app.rafiq.muslim.WX_TB_TAP", A_TL_STEP = "app.rafiq.muslim.WX_TL_STEP", A_MEDIA = "app.rafiq.muslim.WX_MEDIA";
    static final int MAX_PIXELS = 700000;

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) push(c, m, id); scheduleTick(c); }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { push(c, m, id); }

    @Override public void onDeleted(Context c, int[] ids) { for (int id : ids) WxStore.remove(c, id); scheduleTick(c); }

    @Override public void onEnabled(Context c) { scheduleTick(c); }

    @Override public void onDisabled(Context c) { scheduleTick(c); }

    @Override public void onReceive(Context c, Intent in) {
        if (in != null && ACTION_TICK.equals(in.getAction())) {
            try { pushAll(c); scheduleTick(c); } catch (Exception e) { Diag.log(c, "WX_TICK", String.valueOf(e)); }
            return;
        }
        if (in != null && A_TB_TAP.equals(in.getAction())) { WidgetData.tasbeehTap(c); WidgetUpdater.updateAll(c); return; }
        if (in != null && A_MEDIA.equals(in.getAction())) { // the player answers; MediaListener redraws the widget. Meanwhile the pressed button does a short squeeze-and-bounce
            String cmd = in.getStringExtra("cmd");
            MediaNow.send(c, cmd);
            pressAnim(c, cmd, goAsync());
            return;
        }
        if (in != null && A_TL_STEP.equals(in.getAction())) {
            int cur = WidgetData.tlCur(c), n = WidgetData.tlStep(c, cur, in.getIntExtra("dir", 1));
            WidgetData.prefs(c).edit().putInt("tl_cur", n).putString("tl_state", "idle").apply();
            WidgetUpdater.updateAll(c);
            return;
        }
        super.onReceive(c, in);
    }

    /** Tap feedback for the media buttons: squeeze, hold, small overshoot, settle (about 0.3 s, five redraws). The widget is a bitmap, so each frame is a redraw. */
    private static void pressAnim(final Context ctx, String cmd, final BroadcastReceiver.PendingResult pr) {
        final Context c = ctx.getApplicationContext();
        final int b = MediaNow.CMD_PREV.equals(cmd) ? 1 : MediaNow.CMD_TOGGLE.equals(cmd) ? 2 : MediaNow.CMD_NEXT.equals(cmd) ? 3 : -1;
        if (b < 0) { if (pr != null) pr.finish(); return; }
        new Thread(() -> {
            final float[] sc = {0.80f, 0.84f, 1.08f, 0.98f}, gl = {1f, 0.85f, 0.45f, 0.15f};
            final long[] wait = {0, 75, 75, 75};
            try {
                for (int i = 0; i < sc.length; i++) {
                    if (wait[i] > 0) Thread.sleep(wait[i]);
                    MediaNow.pressScale = sc[i]; MediaNow.pressGlow = gl[i]; MediaNow.pressBtn = b;
                    pushMedia(c);
                }
                Thread.sleep(75);
            } catch (Throwable ignored) {
            } finally {
                MediaNow.pressBtn = -1; MediaNow.pressScale = 1f; MediaNow.pressGlow = 0f;
                try { pushMedia(c); } catch (Throwable ignored) { }
                if (pr != null) pr.finish();
            }
        }, "media-press").start();
    }

    static void pushAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : WxStore.liveIds(c)) push(c, m, id);
    }

    /** Size of the widget in dp, from the launcher's options (portrait: min width x max height, landscape: max width x min height). */
    static int[] sizeDp(Context c, AppWidgetManager m, int id) {
        Bundle o = m.getAppWidgetOptions(id);
        boolean land = c.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        int w = o.getInt(land ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int h = o.getInt(land ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (w <= 0) w = 160;
        if (h <= 0) h = 160;
        return new int[]{w, h};
    }

    static void push(Context c, AppWidgetManager m, int id) {
        if (!AuthStore.signedIn(c)) { try { m.updateAppWidget(id, WidgetBase.locked(c)); } catch (Exception ignored) { } return; }
        try {
            JSONObject j = WxStore.cfg(c, id);
            if (j == null) { // first time we see this widget: take the settings the user chose in the app (or the default look)
                j = WxStore.popPending(c);
                if (j == null) j = new JSONObject().put("style", "clk_classic").put("nums", "latin");
                WxStore.put(c, id, j);
                if ("wx_now".equals(j.optString("style")) || "wx_classic".equals(j.optString("style"))) { WeatherWorker.schedulePeriodic(c); WeatherWorker.fetchNow(c); }
            }
            int[] dp = sizeDp(c, m, id);
            float den = c.getResources().getDisplayMetrics().density;
            float w = dp[0] * den, h = dp[1] * den;
            float k = (float) Math.min(1.0, Math.sqrt(MAX_PIXELS / Math.max(1f, w * h)));
            int bw = Math.max(16, Math.round(w * k)), bh = Math.max(16, Math.round(h * k));
            Bitmap bmp = WxCollect.render(c, j, bw, bh, false, den * k);
            RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_wx);
            rv.setImageViewBitmap(R.id.wx_img, bmp);
            String style = j.optString("style");
            rv.setOnClickPendingIntent(R.id.wx_root, tapIntent(c, id, style));
            boolean media = "media_cover".equals(style), net = "net_usage".equals(style), zones = "tl_ctl".equals(style) || "tl_classic".equals(style) || media || net;
            rv.setViewVisibility(R.id.wx_zones, zones ? View.VISIBLE : View.GONE);
            rv.setViewVisibility(R.id.wx_zt, media ? View.GONE : View.VISIBLE);
            rv.setViewVisibility(R.id.wx_mt, media ? View.VISIBLE : View.GONE);
            rv.setViewVisibility(R.id.wx_zb, media ? View.GONE : View.VISIBLE);
            rv.setViewVisibility(R.id.wx_zm, media ? View.VISIBLE : View.GONE);
            if (net) { // «حارس النت»: its own zones (header + one per app row) replace the standard top / bottom ones
                rv.setViewVisibility(R.id.wx_zt, View.GONE);
                rv.setViewVisibility(R.id.wx_zb, View.GONE);
                rv.setViewVisibility(R.id.wx_nz, View.VISIBLE);
                netZones(c, rv, id, j, bh, den * k);
            } else
            if (media) mediaZones(c, rv, id, WxCfg.flag(String.valueOf(j.opt("mMin")), false));
            else if (zones) tilawaZones(c, rv, id, j);
            m.updateAppWidget(id, rv);
        } catch (Throwable e) {
            Diag.log(c, "WIDGET_ERR", "WxWidget: " + e);
            try { m.updateAppWidget(id, WidgetBase.fallback(c)); } catch (Exception ignored) { }
        }
    }

    private static PendingIntent flagged(Context c, int rc, Intent i, boolean service) {
        int f = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        return service ? PendingIntent.getForegroundService(c, rc, i, f) : PendingIntent.getBroadcast(c, rc, i, f);
    }

    /** Recitation remote: previous | play / pause | next. Same actions as the classic recitation widget (TilawaService does the work). */
    static void tilawaZones(Context c, RemoteViews rv, int id, JSONObject j) {
        String st = WidgetData.prefs(c).getString("tl_state", "idle");
        boolean active = "play".equals(st) || "load".equals(st) || "pause".equals(st);
        String lang = j.optString("lang", "auto");
        boolean ar = "ar".equals(lang) || ("auto".equals(lang) && !"en".equals(WidgetData.snap(c).optString("lang", "ar")));
        int base = 100000 + id * 10;
        PendingIntent open = WidgetUpdater.open(c, base, "tilawa");
        PendingIntent play = TilawaWidget.svc(c, base + 1, active ? TilawaService.A_TOGGLE : TilawaService.A_PLAY);
        PendingIntent next = active ? TilawaWidget.svc(c, base + 2, TilawaService.A_NEXT)
                : flagged(c, base + 2, new Intent(c, WxWidget.class).setAction(A_TL_STEP).putExtra("dir", 1), false);
        PendingIntent prev = active ? TilawaWidget.svc(c, base + 3, TilawaService.A_PREV)
                : flagged(c, base + 3, new Intent(c, WxWidget.class).setAction(A_TL_STEP).putExtra("dir", -1), false);
        rv.setOnClickPendingIntent(R.id.wx_zt, open);
        rv.setOnClickPendingIntent(R.id.wx_z2, play);
        rv.setOnClickPendingIntent(R.id.wx_z1, ar ? next : prev); // left slot: in Arabic "next" points left
        rv.setOnClickPendingIntent(R.id.wx_z3, ar ? prev : next);
    }

    /** Media widget: top = open the player (or this widget's settings when nothing is known yet), bottom = equaliser | previous | play / pause | next. */
    static void mediaZones(Context c, RemoteViews rv, int id, boolean only) {
        int base = 100000 + id * 10;
        PendingIntent top = null;
        try {
            MediaNow.Snap s = MediaNow.snap(c, true);
            Intent li = s == null || s.pkg.isEmpty() ? null : c.getPackageManager().getLaunchIntentForPackage(s.pkg);
            if (li != null) top = PendingIntent.getActivity(c, base + 7, li, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        } catch (Throwable ignored) { }
        if (top == null) top = WidgetUpdater.open(c, base + 7, "wxs:" + id);
        rv.setOnClickPendingIntent(R.id.wx_mt, top);
        if (only) { // play / pause only: the right-hand zone is the button (bottom right), the rest of the widget opens the player
            rv.setOnClickPendingIntent(R.id.wx_m0, top);
            rv.setOnClickPendingIntent(R.id.wx_m1, top);
            rv.setOnClickPendingIntent(R.id.wx_m2, top);
            rv.setOnClickPendingIntent(R.id.wx_m3, flagged(c, base + 5, new Intent(c, WxWidget.class).setAction(A_MEDIA).putExtra("cmd", MediaNow.CMD_TOGGLE), false));
            return;
        }
        // previous | play / pause | next: zone borders sit on the slot borders of the centred capsule (WxRender.CAPW); the outer zones belong to the neighbouring button
        PendingIntent next = flagged(c, base + 6, new Intent(c, WxWidget.class).setAction(A_MEDIA).putExtra("cmd", MediaNow.CMD_NEXT), false);
        rv.setOnClickPendingIntent(R.id.wx_m0, flagged(c, base + 4, new Intent(c, WxWidget.class).setAction(A_MEDIA).putExtra("cmd", MediaNow.CMD_PREV), false));
        rv.setOnClickPendingIntent(R.id.wx_m1, flagged(c, base + 5, new Intent(c, WxWidget.class).setAction(A_MEDIA).putExtra("cmd", MediaNow.CMD_TOGGLE), false));
        rv.setOnClickPendingIntent(R.id.wx_m2, next);
        rv.setOnClickPendingIntent(R.id.wx_m3, next);
    }


    private static final int[] NET_ROW = {R.id.wx_n0, R.id.wx_n1, R.id.wx_n2, R.id.wx_n3, R.id.wx_n4, R.id.wx_n5, R.id.wx_n6, R.id.wx_n7};
    private static final int[][] NET_CELL = {
            {R.id.wx_n0a, R.id.wx_n0b, R.id.wx_n0c}, {R.id.wx_n1a, R.id.wx_n1b, R.id.wx_n1c}, {R.id.wx_n2a, R.id.wx_n2b, R.id.wx_n2c}, {R.id.wx_n3a, R.id.wx_n3b, R.id.wx_n3c},
            {R.id.wx_n4a, R.id.wx_n4b, R.id.wx_n4c}, {R.id.wx_n5a, R.id.wx_n5b, R.id.wx_n5c}, {R.id.wx_n6a, R.id.wx_n6b, R.id.wx_n6c}, {R.id.wx_n7a, R.id.wx_n7b, R.id.wx_n7c}};

    /** «حارس النت»: the header opens this widget's settings; in each app row the END third (under the switch) blocks / unblocks that app (the same
     *  row count and split as WxRender.netGuard), the rest of the row opens the settings. Before the one-time VPN consent, the switch opens the consent screen. */
    static void netZones(Context c, RemoteViews rv, int id, JSONObject j, int bhPx, float pxPerDp) {
        WxCfg cfg = WxStore.toCfg(j);
        int n = WxRender.netRows(bhPx, pxPerDp);
        boolean ar = "ar".equals(cfg.lang) || ("auto".equals(cfg.lang) && !"en".equals(WidgetData.snap(c).optString("lang", "ar")));
        int base = 600000 + id * 40;
        PendingIntent settings = WidgetUpdater.open(c, base, "wxs:" + id);
        rv.setOnClickPendingIntent(R.id.wx_nh, settings);
        boolean access = NetUsage.accessOn(c), vpn = NetBlock.vpnReady(c);
        if (vpn) NetBlock.restoreSoon(c); // after a reboot / app update the blocking comes back by itself
        List<NetUsage.App> rows = access ? NetUsage.rows(c, cfg) : new ArrayList<NetUsage.App>();
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        for (int i = 0; i < NET_ROW.length; i++) {
            rv.setViewVisibility(NET_ROW[i], i < n ? View.VISIBLE : View.GONE);
            if (i >= n) continue;
            PendingIntent block = settings;
            if (i < rows.size()) {
                NetUsage.App a = rows.get(i);
                if (vpn || a.blocked) block = PendingIntent.getService(c, base + 1 + i, new Intent(c, NetBlockService.class).setAction(NetBlockService.A_TOGGLE).putExtra("pkg", a.pkg), fl);
                else block = PendingIntent.getActivity(c, base + 1 + i, new Intent(c, NetConsentActivity.class).putExtra("pkg", a.pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), fl);
            }
            int[] cell = NET_CELL[i];
            rv.setOnClickPendingIntent(cell[0], ar ? block : settings); // left third: the end side in Arabic
            rv.setOnClickPendingIntent(cell[1], settings);
            rv.setOnClickPendingIntent(cell[2], ar ? settings : block);
        }
    }
    /** Redraws only the media widgets (called by MediaListener on every track / cover / play-state change and after the files permission is granted). */
    static void pushMedia(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            for (int id : WxStore.liveIds(c)) { JSONObject j = WxStore.cfg(c, id); if (j != null && "media_cover".equals(j.optString("style"))) push(c, m, id); }
        } catch (Throwable e) { Diag.log(c, "WX_MEDIA_PUSH", String.valueOf(e)); }
    }

    static PendingIntent tapIntent(Context c, int id, String style) {
        if ("tb_count".equals(style) || "tb_classic".equals(style)) return flagged(c, 9000 + id, new Intent(c, WxWidget.class).setAction(A_TB_TAP), false);
        if ("wx_now".equals(style) || "wx_classic".equals(style)) return WidgetUpdater.open(c, 9000 + id, "weather");
        if ("q_quran".equals(style) || "qr_classic".equals(style)) {
            JSONObject q = WidgetData.snap(c).optJSONObject("quran");
            return WidgetUpdater.open(c, 9000 + id, q == null ? "quran:1:0" : "quran:" + q.optInt("s", 1) + ":" + q.optInt("a", 0));
        }
        if ("tl_ctl".equals(style) || "tl_classic".equals(style)) return WidgetUpdater.open(c, 9000 + id, "tilawa");
        if ("bar_search".equals(style)) {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/"));
            return PendingIntent.getActivity(c, 9000 + id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
        return WidgetUpdater.open(c, 9000 + id, "wxs:" + id); // opens this widget's settings inside the app
    }

    /** One alarm at the next minute while at least one clock / countdown style is on the home screen. */
    static void scheduleTick(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 7002, new Intent(c, WxWidget.class).setAction(ACTION_TICK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            if (!WxStore.needsTick(c)) { am.cancel(pi); return; }
            long now = System.currentTimeMillis();
            long next = (now / 60000L + 1) * 60000L + 800L;
            am.setAndAllowWhileIdle(AlarmManager.RTC, next, pi);
        } catch (Exception e) { Diag.log(c, "WX_TICK_ERR", String.valueOf(e)); }
    }

    /** Asks the launcher to pin a new styled widget carrying the given settings. */
    static String pin(Context c, JSONObject cfg) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            if (!m.isRequestPinAppWidgetSupported()) return "unsupported";
            WxStore.pushPending(c, cfg);
            return m.requestPinAppWidget(new ComponentName(c, WxWidget.class), null, null) ? "ok" : "unsupported";
        } catch (Exception e) { return "error"; }
    }
}
