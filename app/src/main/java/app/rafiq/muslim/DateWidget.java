package app.rafiq.muslim;

import android.content.Context;
import android.util.SizeF;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Day name, Gregorian date and the hijri date the app itself computed (Umm al-Qura + the user's day offset). */
public class DateWidget extends WidgetBase {
    @Override SizeF[] sizes() { return new SizeF[]{new SizeF(110, 110), new SizeF(200, 110)}; }

    @Override RemoteViews build(Context c, int w, int h) {
        boolean wide = w >= 200;
        RemoteViews rv = new RemoteViews(c.getPackageName(), wide ? R.layout.widget_date_m : R.layout.widget_date_s);
        WidgetUpdater.style(c, rv, R.id.wroot, w, h, 10);
        WidgetUpdater.Pal pl = WidgetUpdater.pal(c);
        WidgetUpdater.head(rv, pl, R.id.d_title);
        rv.setTextColor(R.id.d_day, pl.text);
        rv.setTextColor(R.id.d_date, pl.accent);
        rv.setTextColor(R.id.d_hijri, pl.text);
        rv.setInt(R.id.d_hijri, "setBackgroundResource", pl.chip);
        Date now = new Date();
        Locale ar = Locale.forLanguageTag("ar-u-nu-latn");
        rv.setTextViewText(R.id.d_day, new SimpleDateFormat("EEEE", ar).format(now));
        rv.setTextViewText(R.id.d_date, new SimpleDateFormat(wide ? "d MMMM yyyy" : "d MMMM", ar).format(now));
        String hj = WidgetData.hijriToday(c);
        rv.setTextViewText(R.id.d_hijri, hj.isEmpty() ? "افتح التطبيق لعرض التاريخ الهجري" : hj);
        rv.setOnClickPendingIntent(R.id.wroot, WidgetUpdater.open(c, 102, "cal"));
        return rv;
    }
}
