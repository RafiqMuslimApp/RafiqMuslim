package app.rafiq.muslim;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.SizeF;
import android.widget.RemoteViews;

import org.json.JSONObject;

/** The app's "dhikr of the hour" (same rotation) with a "next" button; tapping the text opens the adhkar page. */
public class AdhkarWidget extends WidgetBase {
    static final String A_NEXT = "app.rafiq.muslim.WIDGET_ADHKAR_NEXT";

    @Override SizeF[] sizes() { return new SizeF[]{new SizeF(110, 110), new SizeF(110, 140)}; }

    @Override RemoteViews build(Context c, int w, int h) {
        boolean tall = h >= 120;
        RemoteViews rv = new RemoteViews(c.getPackageName(), tall ? R.layout.widget_adhkar_m : R.layout.widget_adhkar_s);
        WidgetUpdater.style(c, rv, R.id.wroot, w, h, 12);
        WidgetUpdater.Pal pl = WidgetUpdater.pal(c);
        WidgetUpdater.head(rv, pl, R.id.h_title);
        rv.setTextColor(R.id.a_text, pl.text);
        rv.setTextColor(R.id.a_src, pl.muted);
        rv.setTextColor(R.id.a_next, pl.accent);
        rv.setInt(R.id.a_next, "setBackgroundResource", pl.chip);
        JSONObject d = WidgetData.adhkarNow(c);
        rv.setTextViewText(R.id.a_text, d == null ? "افتح التطبيق مرة واحدة لعرض الأذكار هنا." : d.optString("t"));
        rv.setTextViewText(R.id.a_src, d == null ? " " : d.optString("s"));
        rv.setOnClickPendingIntent(R.id.a_text, WidgetUpdater.open(c, 104, "adhkar"));
        rv.setOnClickPendingIntent(R.id.a_next, WidgetUpdater.bcast(c, 1041, AdhkarWidget.class, A_NEXT));
        return rv;
    }

    @Override public void onReceive(Context c, Intent in) {
        if (in != null && A_NEXT.equals(in.getAction())) { WidgetData.adhkarNext(c); pushAll(c); return; }
        super.onReceive(c, in);
    }
}
