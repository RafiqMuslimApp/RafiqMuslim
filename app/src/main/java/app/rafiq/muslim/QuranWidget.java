package app.rafiq.muslim;

import android.content.Context;
import android.util.SizeF;
import android.widget.RemoteViews;

import org.json.JSONObject;

/** Continue reading: the last Quran position the app saved (or Ayat al-Kursi), text taken unchanged from the app's own Quran data. */
public class QuranWidget extends WidgetBase {
    @Override SizeF[] sizes() { return new SizeF[]{new SizeF(110, 110), new SizeF(110, 140)}; }

    @Override RemoteViews build(Context c, int w, int h) {
        boolean tall = h >= 120;
        RemoteViews rv = new RemoteViews(c.getPackageName(), tall ? R.layout.widget_quran_m : R.layout.widget_quran_s);
        WidgetUpdater.style(c, rv, R.id.wroot, w, h, 12);
        WidgetUpdater.Pal pl = WidgetUpdater.pal(c);
        WidgetUpdater.head(rv, pl, 0);
        rv.setTextColor(R.id.q_title, pl.accent);
        rv.setTextColor(R.id.q_text, pl.text);
        rv.setTextColor(R.id.q_ref, pl.muted);
        JSONObject q = WidgetData.snap(c).optJSONObject("quran");
        if (q == null || q.optString("t").isEmpty()) {
            rv.setTextViewText(R.id.q_title, "المصحف");
            rv.setTextViewText(R.id.q_text, "افتح التطبيق مرة واحدة لعرض آخر قراءة هنا.");
            rv.setTextViewText(R.id.q_ref, " ");
            rv.setOnClickPendingIntent(R.id.wroot, WidgetUpdater.open(c, 106, "quran:1:0"));
        } else {
            boolean kursi = q.optBoolean("kursi", false);
            rv.setTextViewText(R.id.q_title, kursi ? "آية الكرسي" : "تابع القراءة");
            rv.setTextViewText(R.id.q_text, q.optString("t"));
            rv.setTextViewText(R.id.q_ref, "سورة " + q.optString("sn") + " · الآية " + q.optInt("a"));
            rv.setOnClickPendingIntent(R.id.wroot, WidgetUpdater.open(c, 106, "quran:" + q.optInt("s", 1) + ":" + q.optInt("a", 0)));
        }
        return rv;
    }
}
