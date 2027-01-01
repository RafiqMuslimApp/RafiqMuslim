package app.rafiq.muslim;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.SizeF;
import android.widget.RemoteViews;

import org.json.JSONObject;

/** Remote for "روضة التلاوة": plays the reciter/surah chosen in the app through TilawaService (works with the app closed). */
public class TilawaWidget extends WidgetBase {
    static final String A_SEL_NEXT = "app.rafiq.muslim.WIDGET_TL_NEXT", A_SEL_PREV = "app.rafiq.muslim.WIDGET_TL_PREV";

    static PendingIntent svc(Context c, int rc, String action) {
        Intent i = new Intent(c, TilawaService.class).setAction(action);
        return PendingIntent.getForegroundService(c, rc, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override SizeF[] sizes() { return new SizeF[]{new SizeF(110, 110)}; }

    @Override RemoteViews build(Context c, int w, int h) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_tilawa);
        WidgetUpdater.style(c, rv, R.id.wroot, w, h, 8);
        WidgetUpdater.Pal pl = WidgetUpdater.pal(c);
        WidgetUpdater.head(rv, pl, R.id.h_title);
        rv.setTextColor(R.id.l_title, pl.text);
        rv.setTextColor(R.id.l_sub, pl.muted);
        rv.setImageViewResource(R.id.l_prev, pl.prev);
        rv.setImageViewResource(R.id.l_next, pl.next);
        JSONObject tl = WidgetData.snap(c).optJSONObject("tl");
        SharedPreferences p = WidgetData.prefs(c);
        String st = p.getString("tl_state", "idle");
        boolean active = "play".equals(st) || "load".equals(st) || "pause".equals(st);
        if (tl == null || tl.optString("server").isEmpty()) {
            rv.setTextViewText(R.id.l_title, "روضة التلاوة");
            rv.setTextViewText(R.id.l_sub, "اختر قارئًا من التطبيق أولًا");
        } else {
            int cur = WidgetData.tlCur(c);
            rv.setTextViewText(R.id.l_title, "سورة " + WidgetData.tlSurahName(c, cur));
            String sub = tl.optString("r");
            if ("load".equals(st)) sub = "جارٍ التحميل…"; else if ("err".equals(st)) sub = "تعذّر التشغيل، تحقق من الاتصال";
            rv.setTextViewText(R.id.l_sub, sub);
        }
        boolean playing = "play".equals(st) || "load".equals(st);
        rv.setImageViewResource(R.id.l_play, playing ? R.drawable.ic_w_pause : R.drawable.ic_w_play);
        rv.setOnClickPendingIntent(R.id.l_play, svc(c, 1061, active ? TilawaService.A_TOGGLE : TilawaService.A_PLAY));
        rv.setOnClickPendingIntent(R.id.l_next, active ? svc(c, 1062, TilawaService.A_NEXT) : WidgetUpdater.bcast(c, 1063, TilawaWidget.class, A_SEL_NEXT));
        rv.setOnClickPendingIntent(R.id.l_prev, active ? svc(c, 1064, TilawaService.A_PREV) : WidgetUpdater.bcast(c, 1065, TilawaWidget.class, A_SEL_PREV));
        rv.setOnClickPendingIntent(R.id.l_title, WidgetUpdater.open(c, 107, "tilawa"));
        rv.setOnClickPendingIntent(R.id.l_sub, WidgetUpdater.open(c, 107, "tilawa"));
        return rv;
    }

    @Override public void onReceive(Context c, Intent in) {
        String a = in == null ? null : in.getAction();
        if (A_SEL_NEXT.equals(a) || A_SEL_PREV.equals(a)) {
            int cur = WidgetData.tlCur(c), n = WidgetData.tlStep(c, cur, A_SEL_NEXT.equals(a) ? 1 : -1);
            WidgetData.prefs(c).edit().putInt("tl_cur", n).putString("tl_state", "idle").apply();
            pushAll(c);
            return;
        }
        super.onReceive(c, in);
    }
}
