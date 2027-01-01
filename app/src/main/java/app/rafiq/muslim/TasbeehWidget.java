package app.rafiq.muslim;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.SizeF;
import android.widget.RemoteViews;

/** Tap-to-count tasbeeh on the home screen. Taps are kept natively and merged into the app's counters when the app opens (widgetPull). */
public class TasbeehWidget extends WidgetBase {
    static final String A_TAP = "app.rafiq.muslim.WIDGET_TB_TAP", A_RESET = "app.rafiq.muslim.WIDGET_TB_RESET";

    @Override SizeF[] sizes() { return new SizeF[]{new SizeF(110, 110)}; }

    @Override RemoteViews build(Context c, int w, int h) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_tasbeeh);
        WidgetUpdater.style(c, rv, R.id.wroot, w, h, 8);
        WidgetUpdater.Pal pl = WidgetUpdater.pal(c);
        WidgetUpdater.head(rv, pl, 0);
        rv.setTextColor(R.id.t_name, pl.muted);
        rv.setTextColor(R.id.t_target, pl.muted);
        rv.setTextColor(R.id.t_today, pl.muted);
        rv.setTextColor(R.id.t_reset, pl.accent);
        SharedPreferences p = WidgetData.prefs(c);
        String name = p.getString("tb_name", "");
        rv.setTextViewText(R.id.t_name, name.isEmpty() ? "التسبيح" : name);
        rv.setTextViewText(R.id.t_tap, String.valueOf(p.getInt("tb_count", 0)));
        rv.setTextViewText(R.id.t_target, "من " + Math.max(1, p.getInt("tb_target", 33)));
        int today = WidgetData.todayKey().equals(p.getString("tb_day", "")) ? p.getInt("tb_today", 0) : 0;
        rv.setTextViewText(R.id.t_today, "اليوم: " + today);
        rv.setOnClickPendingIntent(R.id.t_tap, WidgetUpdater.bcast(c, 1051, TasbeehWidget.class, A_TAP));
        rv.setOnClickPendingIntent(R.id.t_reset, WidgetUpdater.bcast(c, 1052, TasbeehWidget.class, A_RESET));
        rv.setOnClickPendingIntent(R.id.t_name, WidgetUpdater.open(c, 105, "beads"));
        return rv;
    }

    @Override public void onReceive(Context c, Intent in) {
        String a = in == null ? null : in.getAction();
        if (A_TAP.equals(a)) { WidgetData.tasbeehTap(c); pushAll(c); return; }
        if (A_RESET.equals(a)) { WidgetData.tasbeehReset(c); pushAll(c); return; }
        super.onReceive(c, in);
    }
}
