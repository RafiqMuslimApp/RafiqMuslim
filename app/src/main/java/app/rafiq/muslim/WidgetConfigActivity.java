package app.rafiq.muslim;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.os.Bundle;

/**
 * Settings entry for every widget. The launcher opens it when a widget is added and from the widget's own "Widget settings" menu
 * (long-press on a placed widget). It confirms the widget to the launcher straight away (so adding never gets stuck), then opens the
 * app's widget gallery, where colour, glass, shape, size and text are edited.
 */
public class WidgetConfigActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        int id = AppWidgetManager.INVALID_APPWIDGET_ID;
        Intent in = getIntent();
        if (in != null && in.getExtras() != null) id = in.getExtras().getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        Intent ok = new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        setResult(RESULT_OK, ok);
        try {
            Intent li = new Intent(this, MainActivity.class);
            li.putExtra("route", routeFor(id));
            li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(li);
        } catch (Exception e) { Diag.log(this, "WIDGET_CFG_ERR", String.valueOf(e)); }
        finish();
    }

    /** Styled (multi-shape) widgets open their own editor; the seven original widgets open the control section of the gallery. */
    private String routeFor(int id) {
        try {
            android.appwidget.AppWidgetProviderInfo pi = AppWidgetManager.getInstance(this).getAppWidgetInfo(id);
            String cn = pi == null ? "" : pi.provider.getClassName();
            if (cn.endsWith("WxWidget")) return "wxs:" + id;
            if (!cn.isEmpty()) return "wzg:old";
        } catch (Exception ignored) { }
        return "wzg";
    }
}
