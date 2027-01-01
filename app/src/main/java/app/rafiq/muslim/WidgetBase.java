package app.rafiq.muslim;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.util.SizeF;
import android.widget.RemoteViews;

import java.util.LinkedHashMap;
import java.util.Map;

/** Common provider: renders on update / resize, lets Android 12+ pick the layout for the real size, and never leaves the launcher with a broken widget. */
public abstract class WidgetBase extends AppWidgetProvider {
    abstract RemoteViews build(Context c, int wDp, int hDp);

    /** Layout break-points (dp). With more than one entry, Android 12+ chooses the best fit itself; older versions use the size options. */
    SizeF[] sizes() { return new SizeF[]{new SizeF(110, 110)}; }

    void pushAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, getClass()))) push(c, m, id);
    }

    void push(Context c, AppWidgetManager m, int id) {
        if (!AuthStore.signedIn(c)) { try { m.updateAppWidget(id, locked(c)); } catch (Exception ignored) { } return; }
        try {
            SizeF[] sz = sizes();
            RemoteViews rv;
            if (Build.VERSION.SDK_INT >= 31 && sz.length > 1) {
                Map<SizeF, RemoteViews> map = new LinkedHashMap<>();
                for (SizeF s : sz) map.put(s, build(c, Math.round(s.getWidth()), Math.round(s.getHeight())));
                rv = new RemoteViews(map);
            } else {
                Bundle o = m.getAppWidgetOptions(id);
                int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 110), h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110);
                rv = build(c, w, h);
            }
            m.updateAppWidget(id, rv);
        } catch (Exception e) {
            Diag.log(c, "WIDGET_ERR", getClass().getSimpleName() + ": " + e);
            try { m.updateAppWidget(id, fallback(c)); } catch (Exception ignored) { }
        }
    }

    /** Shown instead of every widget while nobody is signed in: tapping opens the app. */
    static RemoteViews locked(Context c) {
        RemoteViews rv = fallback(c);
        rv.setTextViewText(R.id.f_s, "سجّل الدخول في التطبيق لاستخدام الودجت");
        return rv;
    }

    /** Plain tap-to-open card, shown only if the real layout could not be built. */
    static RemoteViews fallback(Context c) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_fallback);
        rv.setInt(R.id.wroot, "setBackgroundResource", R.drawable.wbg_soft_1);
        rv.setOnClickPendingIntent(R.id.wroot, WidgetUpdater.open(c, 100, null));
        return rv;
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) push(c, m, id); WidgetUpdater.scheduleTick(c); }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { push(c, m, id); }
    @Override public void onEnabled(Context c) { WidgetUpdater.scheduleTick(c); }
    @Override public void onDisabled(Context c) { WidgetUpdater.scheduleTick(c); }
}
